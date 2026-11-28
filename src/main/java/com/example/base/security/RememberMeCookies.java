package com.example.base.security;

import java.time.Duration;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * RememberMeCookies.java
 * @Description
 * <pre>
 *     자동 로그인(로그인 상태 유지) 쿠키 BOARD_REMEMBER_ME 읽기·쓰기
 *       - HttpOnly : 화면 스크립트가 읽을 수 없다. (XSS 로 쿠키를 훔쳐 가지 못하도록)
 *       - SameSite=Lax : 다른 사이트에서 보낸 요청(CSRF)에는 붙지 않는다.
 *       - Secure : 요청이 HTTPS 일 때만 붙인다. (request.isSecure())
 *                  HTTP 로 접속하는 local(localhost)·dev(IP) 에 Secure 를 붙이면 브라우저가 쿠키를 저장하지 않기 때문이다.
 *                  prod 는 Nginx 가 HTTPS 를 처리하고 HTTP 로 넘기므로 server.forward-headers-strategy 로
 *                  X-Forwarded-Proto 를 반영해야 HTTPS 로 판단한다. (application.yml prod)
 *       - Path=/api : API 요청에만 보낸다. 정적 파일(화면) 요청에는 붙지 않는다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.25
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.25        iwlee               최초 생성
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * </pre>
 */
public final class RememberMeCookies {

	public static final String COOKIE_NAME = "BOARD_REMEMBER_ME";

	private static final String COOKIE_PATH = "/api";

	private RememberMeCookies() {
	}

	/**
	 * 요청의 자동 로그인 쿠키 값을 읽는다.
	 * @param request 요청
	 * @return 쿠키 값 ({@code 시리즈:토큰}), 없으면 null
	 */
	public static String read(HttpServletRequest request) {
		Cookie[] cookies = request.getCookies();
		if (cookies == null) {
			return null;
		}
		for (Cookie cookie : cookies) {
			if (COOKIE_NAME.equals(cookie.getName())) {
				return cookie.getValue();
			}
		}
		return null;
	}

	/**
	 * 자동 로그인 쿠키를 응답에 쓴다. 요청이 HTTPS 일 때만 Secure 를 붙인다.
	 * @param request 요청 (HTTPS 여부를 본다)
	 * @param response 쿠키를 쓸 응답
	 * @param value 쿠키 값 ({@code 시리즈:토큰})
	 * @param maxAge 쿠키 유지 기간
	 */
	public static void write(HttpServletRequest request, HttpServletResponse response, String value, Duration maxAge) {
		addCookie(request, response, value, maxAge);
	}

	/**
	 * 자동 로그인 쿠키를 지운다. (유지 기간 0 으로 다시 쓴다)
	 * @param request 요청 (HTTPS 여부를 본다)
	 * @param response 쿠키를 지울 응답
	 */
	public static void clear(HttpServletRequest request, HttpServletResponse response) {
		addCookie(request, response, "", Duration.ZERO);
	}

	private static void addCookie(HttpServletRequest request, HttpServletResponse response, String value,
		Duration maxAge) {
		ResponseCookie cookie = ResponseCookie.from(COOKIE_NAME, value)
			.httpOnly(true)
			.secure(request.isSecure())
			.sameSite("Lax")
			.path(COOKIE_PATH)
			.maxAge(maxAge)
			.build();
		response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
	}
}
