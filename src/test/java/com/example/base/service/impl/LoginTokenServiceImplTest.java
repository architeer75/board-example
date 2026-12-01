package com.example.base.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.base.domain.LoginTokenVo;
import com.example.base.domain.LoginUserVo;
import com.example.base.mapper.AuthMapper;
import com.example.base.mapper.LoginTokenMapper;
import com.example.base.properties.BoardAuthProperties;
import com.example.base.service.LoginTokenService.AutoLogin;
import com.example.base.utils.CryptoUtils;

/**
 * LoginTokenServiceImplTest.java
 * @Description
 * <pre>
 *     자동 로그인(로그인 상태 유지) 토큰 발급·검증·교체·복제 감지 단위 테스트 (DB 불필요)
 * </pre>
 * @Author iwlee
 * @Since 2026.11.28
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.28        iwlee               최초 생성
 * 2026.11.30        iwlee               XxxVo 타입 파라미터 이름을 xxxVo 로 통일
 * 2026.11.30        iwlee               XxxVo 타입 지역 변수 이름을 xxxVo 로 통일
 * 2026.12.01        iwlee               토큰 해시를 CryptoUtils.sha256Hex 로 계산
 * </pre>
 */
@ExtendWith(MockitoExtension.class)
class LoginTokenServiceImplTest {

	private static final String SERIES = "series0123456789abcdefABCDEF_-xyz";
	private static final String TOKEN = "token0123456789abcdefABCDEF_-xyzw";
	private static final String COOKIE = SERIES + ":" + TOKEN;
	private static final String NEWER_TOKEN = "newer0123456789abcdefABCDEF_-xyz";

	@Mock
	private LoginTokenMapper loginTokenMapper;

	@Mock
	private AuthMapper authMapper;

	private LoginTokenServiceImpl loginTokenService;

	@BeforeEach
	void setUp() {
		loginTokenService = new LoginTokenServiceImpl(loginTokenMapper, authMapper, new BoardAuthProperties(5, 14));
	}

	private static LoginTokenVo token(String tokenHash, LocalDateTime expiresAt) {
		LoginTokenVo loginTokenVo = new LoginTokenVo();
		loginTokenVo.setSeries(SERIES);
		loginTokenVo.setUserId("bear83");
		loginTokenVo.setTokenHash(tokenHash);
		loginTokenVo.setExpiresAt(expiresAt);
		return loginTokenVo;
	}

	private static LoginUserVo user(String role, String status) {
		LoginUserVo loginUserVo = new LoginUserVo();
		loginUserVo.setUserId("bear83");
		loginUserVo.setUserName("곰돌이");
		loginUserVo.setUserRole(role);
		loginUserVo.setUserStatus(status);
		return loginUserVo;
	}

	@Test
	void 토큰을_발급하면_DB_에는_해시만_저장한다() {
		String cookie = loginTokenService.issue("bear83", "127.0.0.1", "JUnit");

		String[] parts = cookie.split(":");
		assertEquals(2, parts.length);
		ArgumentCaptor<LoginTokenVo> captor = ArgumentCaptor.forClass(LoginTokenVo.class);
		verify(loginTokenMapper).insertLoginToken(captor.capture());
		assertEquals(parts[0], captor.getValue().getSeries());
		assertEquals(LoginTokenServiceImpl.hash(parts[1]), captor.getValue().getTokenHash());
		assertNotEquals(parts[1], captor.getValue().getTokenHash());
		assertTrue(captor.getValue().getExpiresAt().isAfter(LocalDateTime.now().plusDays(13)));
	}

	@Test
	void 맞는_토큰이면_자동_로그인하고_토큰을_바꾼다() {
		when(loginTokenMapper.selectLoginTokenForUpdate(SERIES))
			.thenReturn(token(LoginTokenServiceImpl.hash(TOKEN), LocalDateTime.now().plusDays(1)));
		when(authMapper.selectLoginUser("bear83")).thenReturn(user("ADMIN", "ACTIVE"));

		Optional<AutoLogin> result = loginTokenService.autoLogin(COOKIE, "127.0.0.1", "JUnit");

		assertTrue(result.isPresent());
		assertTrue(result.get().userSessionVo().isAutoLogin());
		// 관리자 계정이라도 자동 로그인 세션에서는 관리자 권한을 쓸 수 없다.
		assertTrue(result.get().userSessionVo().isAdminRole());
		assertFalse(result.get().userSessionVo().isAdmin());
		assertNotNull(result.get().cookieValue());
		assertNotEquals(COOKIE, result.get().cookieValue());
		verify(loginTokenMapper).updateRotateLoginToken(any());
		verify(authMapper).updateLoginSuccess("bear83");
	}

	@Test
	void 바꾼_직후에는_직전_토큰도_받지만_다시_바꾸지_않는다() {
		LoginTokenVo loginTokenVo = token(LoginTokenServiceImpl.hash(NEWER_TOKEN), LocalDateTime.now().plusDays(1));
		loginTokenVo.setPrevTokenHash(LoginTokenServiceImpl.hash(TOKEN));
		loginTokenVo.setRotatedAt(LocalDateTime.now().minusSeconds(5));
		when(loginTokenMapper.selectLoginTokenForUpdate(SERIES)).thenReturn(loginTokenVo);
		when(authMapper.selectLoginUser("bear83")).thenReturn(user("USER", "ACTIVE"));

		Optional<AutoLogin> result = loginTokenService.autoLogin(COOKIE, "127.0.0.1", "JUnit");

		assertTrue(result.isPresent());
		assertNull(result.get().cookieValue());
		verify(loginTokenMapper, never()).updateRotateLoginToken(any());
	}

	@Test
	void 시리즈는_맞는데_토큰이_다르면_복제로_보고_사용자의_토큰을_모두_지운다() {
		LoginTokenVo loginTokenVo = token(LoginTokenServiceImpl.hash(NEWER_TOKEN), LocalDateTime.now().plusDays(1));
		loginTokenVo.setPrevTokenHash(LoginTokenServiceImpl.hash(TOKEN));
		// 직전 토큰이지만 받아 주는 시간(30초)이 지났다.
		loginTokenVo.setRotatedAt(LocalDateTime.now().minusMinutes(5));
		when(loginTokenMapper.selectLoginTokenForUpdate(SERIES)).thenReturn(loginTokenVo);

		assertTrue(loginTokenService.autoLogin(COOKIE, "127.0.0.1", "JUnit").isEmpty());
		verify(loginTokenMapper).deleteLoginTokensByUser("bear83");
		verify(authMapper, never()).selectLoginUser(anyString());
	}

	@Test
	void 만료된_토큰은_지우고_자동_로그인하지_않는다() {
		when(loginTokenMapper.selectLoginTokenForUpdate(SERIES))
			.thenReturn(token(LoginTokenServiceImpl.hash(TOKEN), LocalDateTime.now().minusMinutes(1)));

		assertTrue(loginTokenService.autoLogin(COOKIE, "127.0.0.1", "JUnit").isEmpty());
		verify(loginTokenMapper).deleteLoginToken(SERIES);
	}

	@Test
	void 잠긴_계정은_자동_로그인하지_않고_토큰을_모두_지운다() {
		when(loginTokenMapper.selectLoginTokenForUpdate(SERIES))
			.thenReturn(token(LoginTokenServiceImpl.hash(TOKEN), LocalDateTime.now().plusDays(1)));
		when(authMapper.selectLoginUser("bear83")).thenReturn(user("USER", "LOCKED"));

		assertTrue(loginTokenService.autoLogin(COOKIE, "127.0.0.1", "JUnit").isEmpty());
		verify(loginTokenMapper).deleteLoginTokensByUser("bear83");
		verify(loginTokenMapper, never()).updateRotateLoginToken(any());
	}

	@Test
	void 형식이_틀린_쿠키는_DB_를_조회하지_않는다() {
		assertTrue(loginTokenService.autoLogin("not-a-token", "127.0.0.1", "JUnit").isEmpty());
		assertTrue(loginTokenService.autoLogin("a:b:c", "127.0.0.1", "JUnit").isEmpty());
		verify(loginTokenMapper, never()).selectLoginTokenForUpdate(anyString());
	}

	@Test
	void 다른_사용자의_쿠키는_관리자_로그인할_때_지운다() {
		when(loginTokenMapper.selectLoginToken(SERIES))
			.thenReturn(token(LoginTokenServiceImpl.hash(TOKEN), LocalDateTime.now().plusDays(1)));

		assertFalse(loginTokenService.revokeUnlessOwner(COOKIE, "BEAR83"));
		assertTrue(loginTokenService.revokeUnlessOwner(COOKIE, "system"));
		verify(loginTokenMapper).deleteLoginToken(SERIES);
	}
}
