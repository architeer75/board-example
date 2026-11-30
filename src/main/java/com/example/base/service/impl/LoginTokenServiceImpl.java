package com.example.base.service.impl;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.base.domain.LoginTokenVo;
import com.example.base.domain.LoginUserVo;
import com.example.base.domain.UserSessionVo;
import com.example.base.mapper.AuthMapper;
import com.example.base.mapper.LoginTokenMapper;
import com.example.base.properties.BoardAuthProperties;
import com.example.base.service.LoginTokenService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * LoginTokenServiceImpl.java
 * @Description
 * <pre>
 *     자동 로그인(로그인 상태 유지) 토큰 서비스 구현 (Spring Security PersistentTokenBasedRememberMeServices 와 같은 방식)
 *       - 자동 로그인 검사 순서 : 쿠키 형식 → 시리즈 존재(행 잠금) → 만료 → 토큰 일치 → 계정 상태(ACTIVE)
 *       - 토큰은 자동 로그인할 때마다 바꾼다. 시리즈는 맞는데 토큰이 다르면 누군가 쿠키를 복제해 먼저 쓴 것으로 보고
 *         그 사용자의 토큰을 모두 지운다. (모든 기기에서 다시 로그인해야 한다)
 *         단, 세션이 끊긴 직후 화면이 동시에 여러 요청을 보내면 첫 요청이 토큰을 바꾼 뒤 나머지는 직전 토큰으로 온다.
 *         그래서 바꾼 뒤 PREVIOUS_TOKEN_GRACE(30초) 동안은 직전 토큰도 받는다. (토큰은 다시 바꾸지 않는다)
 *       - 계정이 정상(ACTIVE)이 아니면(잠김·탈퇴) 그 사용자의 토큰을 모두 지운다. 권한은 DB 의 현재 값으로 세션을 만든다.
 *       - 자동 로그인 세션은 autoLogin = true 로, 관리자 계정이라도 관리자 권한을 쓸 수 없다. (UserSessionVo.isAdmin)
 * </pre>
 * @Author iwlee
 * @Since 2026.11.28
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.28        iwlee               최초 생성
 * 2026.11.30        iwlee               XxxVo 타입 지역 변수 이름을 xxxVo 로 통일
 * </pre>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LoginTokenServiceImpl implements LoginTokenService {

	/** 토큰을 바꾼 뒤 직전 토큰을 받아 주는 시간 (동시에 온 요청용) */
	static final Duration PREVIOUS_TOKEN_GRACE = Duration.ofSeconds(30);

	/** 시리즈·토큰 길이 (바이트, Base64URL 로 43자) */
	private static final int RANDOM_BYTES = 32;

	/** 쿠키 값의 시리즈·토큰 형식 (Base64URL, 패딩 없음) */
	private static final Pattern PART = Pattern.compile("^[A-Za-z0-9_-]{16,64}$");

	/** User-Agent 저장 길이 (TB_BOARD_LOGIN_TOKEN.USER_AGENT) */
	private static final int USER_AGENT_MAX = 500;

	private static final SecureRandom RANDOM = new SecureRandom();

	private final LoginTokenMapper loginTokenMapper;
	private final AuthMapper authMapper;
	private final BoardAuthProperties authProperties;

	@Override
	public boolean isEnabled() {
		return authProperties.rememberMeEnabled();
	}

	@Override
	public Duration validity() {
		return Duration.ofDays(authProperties.rememberMeDays());
	}

	@Override
	@Transactional
	public String issue(String userId, String clientIp, String userAgent) {
		LocalDateTime now = LocalDateTime.now();
		loginTokenMapper.deleteExpiredLoginTokens(userId, now);

		String series = randomValue();
		String token = randomValue();
		LoginTokenVo loginTokenVo = new LoginTokenVo();
		loginTokenVo.setSeries(series);
		loginTokenVo.setUserId(userId);
		loginTokenVo.setTokenHash(hash(token));
		loginTokenVo.setExpiresAt(now.plus(validity()));
		loginTokenVo.setLastUsedAt(now);
		loginTokenVo.setClientIp(clientIp);
		loginTokenVo.setUserAgent(StringUtils.truncate(userAgent, USER_AGENT_MAX));
		loginTokenMapper.insertLoginToken(loginTokenVo);
		log.info("자동 로그인 토큰 발급 [{}] {}일", userId, authProperties.rememberMeDays());
		return series + ":" + token;
	}

	@Override
	@Transactional
	public Optional<AutoLogin> autoLogin(String cookieValue, String clientIp, String userAgent) {
		String[] parts = parse(cookieValue);
		if (parts == null) {
			log.info("자동 로그인 실패 : 쿠키 형식 오류");
			return Optional.empty();
		}
		LoginTokenVo loginTokenVo = loginTokenMapper.selectLoginTokenForUpdate(parts[0]);
		if (loginTokenVo == null) {
			log.info("자동 로그인 실패 : 없는 토큰 (로그아웃·만료·삭제)");
			return Optional.empty();
		}
		LocalDateTime now = LocalDateTime.now();
		if (loginTokenVo.getExpiresAt().isBefore(now)) {
			loginTokenMapper.deleteLoginToken(loginTokenVo.getSeries());
			log.info("자동 로그인 실패 [{}] 만료된 토큰", loginTokenVo.getUserId());
			return Optional.empty();
		}

		String tokenHash = hash(parts[1]);
		boolean current = matches(tokenHash, loginTokenVo.getTokenHash());
		boolean previous = !current && matches(tokenHash, loginTokenVo.getPrevTokenHash())
			&& loginTokenVo.getRotatedAt() != null
			&& loginTokenVo.getRotatedAt().plus(PREVIOUS_TOKEN_GRACE).isAfter(now);
		if (!current && !previous) {
			loginTokenMapper.deleteLoginTokensByUser(loginTokenVo.getUserId());
			log.warn("자동 로그인 거절 [{}] 토큰 불일치 - 쿠키 복제가 의심되어 이 사용자의 자동 로그인 토큰을 모두 지운다. ip={}",
				loginTokenVo.getUserId(), clientIp);
			return Optional.empty();
		}

		LoginUserVo loginUserVo = authMapper.selectLoginUser(loginTokenVo.getUserId());
		if (loginUserVo == null || !LoginUserVo.STATUS_ACTIVE.equals(loginUserVo.getUserStatus())) {
			loginTokenMapper.deleteLoginTokensByUser(loginTokenVo.getUserId());
			log.info("자동 로그인 실패 [{}] 사용할 수 없는 계정 ({})", loginTokenVo.getUserId(),
				loginUserVo == null ? "없음" : loginUserVo.getUserStatus());
			return Optional.empty();
		}

		String newCookieValue = null;
		if (current) {
			String token = randomValue();
			loginTokenVo.setTokenHash(hash(token));
			loginTokenVo.setRotatedAt(now);
			loginTokenVo.setExpiresAt(now.plus(validity()));
			loginTokenVo.setLastUsedAt(now);
			loginTokenVo.setClientIp(clientIp);
			loginTokenVo.setUserAgent(StringUtils.truncate(userAgent, USER_AGENT_MAX));
			loginTokenMapper.updateRotateLoginToken(loginTokenVo);
			authMapper.updateLoginSuccess(loginUserVo.getUserId());
			newCookieValue = loginTokenVo.getSeries() + ":" + token;
		}
		log.info("자동 로그인 [{}] ip={}{}", loginUserVo.getUserId(), clientIp, current ? "" : " (직전 토큰, 동시 요청)");

		UserSessionVo userSessionVo = UserSessionVo.builder()
			.userId(loginUserVo.getUserId())
			.userName(loginUserVo.getUserName())
			.email(loginUserVo.getEmail())
			.userRole(loginUserVo.getUserRole())
			.userIp(clientIp)
			.loginAt(now)
			.autoLogin(true)
			.build();
		return Optional.of(new AutoLogin(userSessionVo, newCookieValue));
	}

	@Override
	@Transactional
	public void revoke(String cookieValue) {
		String[] parts = parse(cookieValue);
		if (parts != null) {
			loginTokenMapper.deleteLoginToken(parts[0]);
		}
	}

	@Override
	@Transactional
	public void revokeAll(String userId) {
		int deleted = loginTokenMapper.deleteLoginTokensByUser(userId);
		if (deleted > 0) {
			log.info("자동 로그인 토큰 전체 폐기 [{}] {}건", userId, deleted);
		}
	}

	@Override
	@Transactional
	public boolean revokeUnlessOwner(String cookieValue, String userId) {
		String[] parts = parse(cookieValue);
		if (parts == null) {
			return true;
		}
		LoginTokenVo loginTokenVo = loginTokenMapper.selectLoginToken(parts[0]);
		if (loginTokenVo == null) {
			return true;
		}
		if (StringUtils.equalsIgnoreCase(loginTokenVo.getUserId(), userId)) {
			return false;
		}
		loginTokenMapper.deleteLoginToken(loginTokenVo.getSeries());
		return true;
	}

	/** "series:토큰" → [series, 토큰]. 형식이 틀리면 null */
	private static String[] parse(String cookieValue) {
		String[] parts = StringUtils.split(cookieValue, ':');
		if (parts == null || parts.length != 2 || !PART.matcher(parts[0]).matches()
			|| !PART.matcher(parts[1]).matches()) {
			return null;
		}
		return parts;
	}

	private static String randomValue() {
		byte[] bytes = new byte[RANDOM_BYTES];
		RANDOM.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	/** SHA-256 해시 (16진수 64자) */
	static String hash(String token) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("SHA-256 을 쓸 수 없다.", e);
		}
	}

	/** 해시 비교 (비교 시간으로 값을 추측하지 못하도록 고정 시간 비교) */
	private static boolean matches(String hash, String expected) {
		return expected != null && MessageDigest.isEqual(hash.getBytes(StandardCharsets.US_ASCII),
			expected.getBytes(StandardCharsets.US_ASCII));
	}
}
