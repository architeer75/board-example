package com.example.base.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.example.base.domain.LoginRequestVo;
import com.example.base.domain.LoginUserVo;
import com.example.base.domain.UserSessionVo;
import com.example.base.exception.BusinessException;
import com.example.base.exception.ErrorCode;
import com.example.base.mapper.AuthMapper;
import com.example.base.properties.BoardAuthProperties;

/**
 * AuthServiceImplTest.java
 * @Description
 * <pre>
 *     로그인 / 관리자 로그인(어드민) / 연속 실패 잠금 단위 테스트 (DB 불필요)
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
 * 2026.12.01        iwlee               LoginVo → LoginRequestVo 이름 변경
 * </pre>
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

	private static final int MAX_LOGIN_FAIL = 5;

	@Mock
	private AuthMapper authMapper;

	private final PasswordEncoder passwordEncoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();

	private AuthServiceImpl authService;

	@BeforeEach
	void setUp() {
		authService = new AuthServiceImpl(authMapper, passwordEncoder, new BoardAuthProperties(MAX_LOGIN_FAIL, 14));
	}

	private LoginUserVo user(String userId, String role, String status) {
		LoginUserVo loginUserVo = new LoginUserVo();
		loginUserVo.setUserId(userId);
		loginUserVo.setPassword(passwordEncoder.encode("1"));
		loginUserVo.setUserName(userId);
		loginUserVo.setUserRole(role);
		loginUserVo.setUserStatus(status);
		loginUserVo.setLoginFailCnt(0);
		return loginUserVo;
	}

	private static LoginRequestVo login(String userId, String password) {
		LoginRequestVo loginRequestVo = new LoginRequestVo();
		loginRequestVo.setUserId(userId);
		loginRequestVo.setPassword(password);
		return loginRequestVo;
	}

	@Test
	void 관리자는_관리자_로그인에_성공한다() {
		when(authMapper.selectLoginUser("system")).thenReturn(user("system", "ADMIN", "ACTIVE"));

		UserSessionVo userSessionVo = authService.adminLogin(login("system", "1"), "127.0.0.1");

		assertEquals("system", userSessionVo.getUserId());
		verify(authMapper).updateLoginSuccess("system");
	}

	@Test
	void 관리자가_아니면_관리자_로그인을_거절하고_로그인_성공으로_기록하지_않는다() {
		when(authMapper.selectLoginUser("bear83")).thenReturn(user("bear83", "USER", "ACTIVE"));

		BusinessException ex = assertThrows(BusinessException.class,
			() -> authService.adminLogin(login("bear83", "1"), "127.0.0.1"));

		assertEquals(ErrorCode.ADMIN_ONLY, ex.getErrorCode());
		verify(authMapper, never()).updateLoginSuccess(anyString());
	}

	@Test
	void 일반_로그인은_관리자가_아니어도_성공한다() {
		when(authMapper.selectLoginUser("bear83")).thenReturn(user("bear83", "USER", "ACTIVE"));

		assertEquals("bear83", authService.login(login("bear83", "1"), "127.0.0.1").getUserId());
	}

	@Test
	void 비밀번호가_틀리면_잠금_기준_횟수와_함께_실패_횟수를_올린다() {
		when(authMapper.selectLoginUser("bear83")).thenReturn(user("bear83", "USER", "ACTIVE"));

		BusinessException ex = assertThrows(BusinessException.class,
			() -> authService.login(login("bear83", "wrong"), "127.0.0.1"));

		assertEquals(ErrorCode.LOGIN_FAILED, ex.getErrorCode());
		verify(authMapper).updateLoginFail("bear83", MAX_LOGIN_FAIL);
	}

	@Test
	void 잠긴_계정은_비밀번호가_맞아도_로그인할_수_없다() {
		when(authMapper.selectLoginUser("bear83")).thenReturn(user("bear83", "ADMIN", "LOCKED"));

		BusinessException ex = assertThrows(BusinessException.class,
			() -> authService.adminLogin(login("bear83", "1"), "127.0.0.1"));

		assertEquals(ErrorCode.ACCOUNT_UNAVAILABLE, ex.getErrorCode());
	}
}
