package com.example.base.controller;

import org.springframework.http.HttpHeaders;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.base.domain.ApiResponse;
import com.example.base.domain.LoginRequestVo;
import com.example.base.domain.UserSessionVo;
import com.example.base.security.RememberMeCookies;
import com.example.base.service.AuthService;
import com.example.base.service.LoginTokenService;
import com.example.base.utils.SessionUtils;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * AuthController.java
 * @Description
 * <pre>
 *     로그인 / 로그아웃 / 로그인 사용자 조회 컨트롤러
 *       - 로그인 성공 시 기존 세션을 버리고 새 세션을 만든 뒤 UserSessionVo 하나를 USER_SESSION 속성으로 보관한다.
 *         (세션 ID 를 새로 발급하므로 세션 고정 공격을 막는다)
 *       - 세션 유효 시간은 server.servlet.session.timeout (application.yml) 을 따른다.
 *       - 관리자 로그인(어드민 /admin)은 관리자(USER_ROLE = ADMIN)만 성공한다. 세션은 일반 로그인과 같은 USER_SESSION 하나다.
 *       - 로그인 상태 유지(rememberMe)를 고르면 자동 로그인 쿠키(BOARD_REMEMBER_ME)를 발급한다. (LoginTokenService)
 *         로그인할 때마다 이 브라우저의 이전 자동 로그인 토큰은 버린다. 관리자 로그인은 자동 로그인 쿠키를 발급하지 않으며,
 *         쿠키가 다른 사용자 것일 때만 버린다. (같은 사용자의 일반 게시판 자동 로그인은 유지)
 *       - 로그아웃하면 자동 로그인 토큰도 지운다.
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
 * 2026.12.01        iwlee               LoginVo → LoginRequestVo 이름 변경
 * </pre>
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth/v1")
@Tag(name = "Auth Controller", description = "로그인 세션을 만들고 없애는 컨트롤러다. 로그인 외 모든 /api 는 로그인 세션이 필요하다.")
public class AuthController {

	private final AuthService authService;
	private final LoginTokenService loginTokenService;

	/**
	 * 로그인 ID 와 비밀번호를 검증하고 로그인 세션을 만든다.
	 * 로그인 상태 유지(rememberMe)를 고르면 자동 로그인 쿠키를 발급하고, 아니면 이 브라우저의 이전 자동 로그인 토큰을 지운다.
	 * @param loginRequestVo 로그인 요청 (로그인 ID, 비밀번호, 로그인 상태 유지)
	 * @param request 요청 (접속 IP, 기존 세션·쿠키)
	 * @param response 응답 (자동 로그인 쿠키를 쓴다)
	 * @return 로그인 사용자 세션 정보
	 */
	@PostMapping("/login")
	@Operation(summary = "00-01. 로그인", description = "로그인 ID 와 비밀번호를 검증하고 로그인 세션(JSESSIONID 쿠키)을 만든다. "
		+ "rememberMe 가 true 면 자동 로그인 쿠키(BOARD_REMEMBER_ME)도 발급한다. 샘플이므로 모든 사용자의 비밀번호는 1 이다.")
	public ApiResponse<UserSessionVo> login(@RequestBody @Valid LoginRequestVo loginRequestVo,
		HttpServletRequest request, HttpServletResponse response) {
		UserSessionVo userSessionVo = authService.login(loginRequestVo, request.getRemoteAddr());

		// 이 브라우저의 이전 자동 로그인 토큰은 버리고, 로그인 상태 유지를 골랐으면 새로 발급한다. (Set-Cookie 는 한 번만)
		String oldCookieValue = RememberMeCookies.read(request);
		if (oldCookieValue != null) {
			loginTokenService.revoke(oldCookieValue);
		}
		if (loginRequestVo.isRememberMe() && loginTokenService.isEnabled()) {
			String cookieValue = loginTokenService.issue(userSessionVo.getUserId(), request.getRemoteAddr(),
				request.getHeader(HttpHeaders.USER_AGENT));
			RememberMeCookies.write(request, response, cookieValue, loginTokenService.validity());
		} else if (oldCookieValue != null) {
			RememberMeCookies.clear(request, response);
		}
		return ApiResponse.ok(SessionUtils.startSession(request, userSessionVo));
	}

	/**
	 * 관리자 로그인(어드민)을 처리한다. 관리자가 아니면 세션을 만들지 않고 403 ADMIN_ONLY 로 응답한다.
	 * 자동 로그인 쿠키는 발급하지 않으며, 쿠키가 다른 사용자 것일 때만 지운다.
	 * @param loginRequestVo 로그인 요청 (로그인 ID, 비밀번호. 로그인 상태 유지는 무시한다)
	 * @param request 요청 (접속 IP, 기존 세션·쿠키)
	 * @param response 응답 (다른 사용자의 자동 로그인 쿠키를 지운다)
	 * @return 관리자 세션 정보
	 */
	@PostMapping("/admin/login")
	@Operation(summary = "00-04. 관리자 로그인 (어드민)",
		description = "00-01 과 같이 검증한 뒤 관리자(USER_ROLE = ADMIN)만 로그인 세션을 만든다. "
			+ "관리자가 아니면 세션을 만들지 않고 403 ADMIN_ONLY 로 응답한다.")
	public ApiResponse<UserSessionVo> adminLogin(@RequestBody @Valid LoginRequestVo loginRequestVo,
		HttpServletRequest request, HttpServletResponse response) {
		UserSessionVo userSessionVo = authService.adminLogin(loginRequestVo, request.getRemoteAddr());

		String cookieValue = RememberMeCookies.read(request);
		if (cookieValue != null && loginTokenService.revokeUnlessOwner(cookieValue, userSessionVo.getUserId())) {
			RememberMeCookies.clear(request, response);
		}
		return ApiResponse.ok(SessionUtils.startSession(request, userSessionVo));
	}

	/**
	 * 로그인 세션과 이 브라우저의 자동 로그인 토큰을 없앤다. 세션이 없어도 성공으로 응답한다.
	 * @param request 요청 (세션, 자동 로그인 쿠키)
	 * @param response 응답 (자동 로그인 쿠키를 지운다)
	 * @return 성공 응답 (본문 데이터 없음)
	 */
	@PostMapping("/logout")
	@Operation(summary = "00-02. 로그아웃", description = "로그인 세션과 자동 로그인 토큰(쿠키)을 없앤다. 세션이 없어도 성공으로 응답한다.")
	public ApiResponse<Void> logout(HttpServletRequest request, HttpServletResponse response) {
		revokeRememberMe(request, response);
		HttpSession session = request.getSession(false);
		if (session != null) {
			session.invalidate();
		}
		return ApiResponse.ok();
	}

	/** 이 브라우저의 자동 로그인 토큰을 지우고 쿠키도 지운다. */
	private void revokeRememberMe(HttpServletRequest request, HttpServletResponse response) {
		String cookieValue = RememberMeCookies.read(request);
		if (cookieValue != null) {
			loginTokenService.revoke(cookieValue);
			RememberMeCookies.clear(request, response);
		}
	}

	/**
	 * 현재 로그인 세션의 사용자 정보를 조회한다. 세션이 없으면 Spring Security 가 401 로 응답한다.
	 * @param userSessionVo 로그인 사용자 (인증 주체)
	 * @return 로그인 사용자 세션 정보
	 */
	@GetMapping("/me")
	@Operation(summary = "00-03. 로그인 사용자 조회", description = "현재 로그인 세션의 사용자 정보(UserSessionVo)를 조회한다. 세션이 없으면 401 이다.")
	public ApiResponse<UserSessionVo> me(
		@Parameter(hidden = true) @AuthenticationPrincipal UserSessionVo userSessionVo) {
		return ApiResponse.ok(userSessionVo);
	}
}
