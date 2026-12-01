package com.example.base.filter;

import java.io.IOException;
import java.util.Optional;
import java.util.Set;

import org.springframework.http.HttpHeaders;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import com.example.base.security.RememberMeCookies;
import com.example.base.service.LoginTokenService;
import com.example.base.service.LoginTokenService.AutoLogin;
import com.example.base.utils.SessionUtils;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * RememberMeFilter.java
 * @Description
 * <pre>
 *     자동 로그인 필터 (SecurityConfig 에서 Spring Security 필터 체인의 SecurityContextHolderFilter 앞에 둔다)
 *       - API 요청(/api/**)에 로그인 세션이 없고 자동 로그인 쿠키가 있으면 토큰을 확인해 새 로그인 세션을 만든다.
 *         그 뒤 UserSessionSecurityContextRepository 가 새 세션을 읽으므로 요청은 로그인된 상태로 처리된다.
 *       - 토큰이 바뀌면 새 쿠키를 내려 주고, 쓸모없는 쿠키(없는·만료·복제 의심·계정 비정상)는 지운다.
 *       - 로그인·관리자 로그인·로그아웃 요청에서는 자동 로그인하지 않는다. (AuthController 가 쿠키를 직접 다룬다)
 *       - 자동 로그인 중 오류가 나도 요청은 로그인하지 않은 상태로 계속 진행한다. (401 은 Spring Security 가 응답한다)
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
 * </pre>
 */
@Slf4j
@RequiredArgsConstructor
public class RememberMeFilter extends OncePerRequestFilter {

	private static final Set<String> SKIP_PATHS = Set.of(
		"/api/auth/v1/login",
		"/api/auth/v1/admin/login",
		"/api/auth/v1/logout");

	private final LoginTokenService loginTokenService;

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		String path = request.getRequestURI().substring(request.getContextPath().length());
		return !loginTokenService.isEnabled()
			|| CorsUtils.isPreFlightRequest(request)
			|| !path.startsWith("/api/")
			|| SKIP_PATHS.contains(path);
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
		throws ServletException, IOException {
		String cookieValue = RememberMeCookies.read(request);
		if (cookieValue != null && !SessionUtils.hasUserSession(request)) {
			try {
				Optional<AutoLogin> autoLogin = loginTokenService.autoLogin(cookieValue, request.getRemoteAddr(),
					request.getHeader(HttpHeaders.USER_AGENT));
				if (autoLogin.isPresent()) {
					SessionUtils.startSession(request, autoLogin.get().userSessionVo());
					if (autoLogin.get().cookieValue() != null) {
						RememberMeCookies.write(request, response, autoLogin.get().cookieValue(),
							loginTokenService.validity());
					}
				} else {
					RememberMeCookies.clear(request, response);
				}
			} catch (RuntimeException e) {
				log.warn("자동 로그인 처리 중 오류 - 로그인하지 않은 상태로 진행한다. {}", e.getMessage(), e);
			}
		}
		chain.doFilter(request, response);
	}
}
