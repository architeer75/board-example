package com.example.base.service.impl;

import java.time.LocalDateTime;

import org.apache.commons.lang3.StringUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.base.domain.LoginUserVo;
import com.example.base.domain.LoginVo;
import com.example.base.domain.UserSessionVo;
import com.example.base.exception.BusinessException;
import com.example.base.exception.ErrorCode;
import com.example.base.mapper.AuthMapper;
import com.example.base.properties.BoardAuthProperties;
import com.example.base.service.AuthService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * AuthServiceImpl.java
 * @Description
 * <pre>
 *     로그인 서비스 구현
 *       - 로그인 ID 가 없거나 비밀번호가 틀리면 같은 오류(LOGIN_FAILED)로 응답해 계정 존재 여부를 숨긴다.
 *       - 잠김/탈퇴 계정은 비밀번호가 맞을 때만 ACCOUNT_UNAVAILABLE 로 알려 준다.
 *       - 비밀번호가 틀리면 LOGIN_FAIL_CNT 를 올린다. 예외로 끝나도 이 갱신은 커밋해야 하므로 noRollbackFor 를 둔다.
 *         연속 실패가 board.auth.max-login-fail(기본 5)에 이르면 정상(ACTIVE) 계정을 잠근다(LOCKED).
 *         잠긴 계정은 관리자가 어드민 사용자 관리에서 잠금 해제한다.
 *       - 관리자 로그인(어드민)은 같은 검증을 거친 뒤 관리자(USER_ROLE = ADMIN)가 아니면 403 ADMIN_ONLY 로 거절한다.
 *         이때는 로그인 성공으로 기록하지 않고 세션도 만들지 않는다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.09
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.09        iwlee               최초 생성
 * 2026.11.09        iwlee               com.example.auth 패키지를 com.example.base 로 통합
 * 2026.11.12        iwlee               사용자 ID 를 로그인 ID(문자열)로 변경 (일련번호 USER_ID 제거)
 * 2026.11.25        iwlee               관리자 로그인(어드민), 연속 로그인 실패 시 계정 잠금 추가
 * 2026.11.26        iwlee               설정 클래스 패키지 변경 (base.config → base.properties)
 * </pre>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

	private final AuthMapper authMapper;
	private final PasswordEncoder passwordEncoder;
	private final BoardAuthProperties authProperties;

	@Override
	@Transactional(noRollbackFor = BusinessException.class)
	public UserSessionVo login(LoginVo login, String clientIp) {
		return authenticate(login, clientIp, false);
	}

	@Override
	@Transactional(noRollbackFor = BusinessException.class)
	public UserSessionVo adminLogin(LoginVo login, String clientIp) {
		return authenticate(login, clientIp, true);
	}

	/**
	 * 로그인 검증 순서 : 사용자 존재 → 비밀번호 → 계정 상태 → (어드민이면) 관리자 권한
	 *
	 * @param adminOnly true 면 관리자(USER_ROLE = ADMIN)만 로그인할 수 있다.
	 */
	private UserSessionVo authenticate(LoginVo login, String clientIp, boolean adminOnly) {
		LoginUserVo user = authMapper.selectLoginUser(StringUtils.trim(login.getUserId()));

		if (user == null || user.getPassword() == null) {
			log.info("로그인 실패 [{}] 없는 사용자 또는 비밀번호 미설정", login.getUserId());
			throw new BusinessException(ErrorCode.LOGIN_FAILED);
		}
		if (!passwordEncoder.matches(login.getPassword(), user.getPassword())) {
			int maxLoginFail = authProperties.maxLoginFail();
			int failCnt = (user.getLoginFailCnt() == null ? 0 : user.getLoginFailCnt()) + 1;
			authMapper.updateLoginFail(user.getUserId(), maxLoginFail);
			log.info("로그인 실패 [{}] 비밀번호 불일치 (연속 {}회)", user.getUserId(), failCnt);
			if (maxLoginFail > 0 && failCnt >= maxLoginFail && LoginUserVo.STATUS_ACTIVE.equals(user.getUserStatus())) {
				log.warn("계정 잠금 [{}] 연속 로그인 실패 {}회", user.getUserId(), failCnt);
			}
			throw new BusinessException(ErrorCode.LOGIN_FAILED);
		}
		if (!LoginUserVo.STATUS_ACTIVE.equals(user.getUserStatus())) {
			log.info("로그인 실패 [{}] 사용할 수 없는 계정 ({})", user.getUserId(), user.getUserStatus());
			throw new BusinessException(ErrorCode.ACCOUNT_UNAVAILABLE);
		}
		if (adminOnly && !UserSessionVo.ROLE_ADMIN.equals(user.getUserRole())) {
			log.info("관리자 로그인 거절 [{}] 관리자가 아님 ({})", user.getUserId(), user.getUserRole());
			throw new BusinessException(ErrorCode.ADMIN_ONLY);
		}

		authMapper.updateLoginSuccess(user.getUserId());
		log.info("{} [{}] ip={}", adminOnly ? "관리자 로그인" : "로그인", user.getUserId(), clientIp);

		return UserSessionVo.builder()
			.userId(user.getUserId())
			.userName(user.getUserName())
			.email(user.getEmail())
			.userRole(user.getUserRole())
			.userIp(clientIp)
			.loginAt(LocalDateTime.now())
			.build();
	}
}
