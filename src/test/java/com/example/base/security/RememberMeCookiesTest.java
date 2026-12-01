package com.example.base.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import jakarta.servlet.http.Cookie;

/**
 * RememberMeCookiesTest.java
 * @Description
 * <pre>
 *     자동 로그인 쿠키(BOARD_REMEMBER_ME) 읽기·쓰기·지우기 단위 테스트
 * </pre>
 * @Author iwlee
 * @Since 2026.12.01
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.12.01        iwlee               최초 생성
 * </pre>
 */
class RememberMeCookiesTest {

	@Test
	void 쿠키가_없으면_null_이다() {
		assertNull(RememberMeCookies.read(new MockHttpServletRequest()));
	}

	@Test
	void 다른_쿠키만_있으면_null_이다() {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setCookies(new Cookie("JSESSIONID", "abc"));

		assertNull(RememberMeCookies.read(request));
	}

	@Test
	void 자동_로그인_쿠키_값을_읽는다() {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setCookies(new Cookie("JSESSIONID", "abc"), new Cookie(RememberMeCookies.COOKIE_NAME, "series:token"));

		assertEquals("series:token", RememberMeCookies.read(request));
	}

	@Test
	void HTTP_요청에는_Secure_없이_HttpOnly_SameSite_Lax_로_쓴다() {
		MockHttpServletResponse response = new MockHttpServletResponse();

		RememberMeCookies.write(new MockHttpServletRequest(), response, "series:token", Duration.ofDays(14));

		String setCookie = response.getHeader(HttpHeaders.SET_COOKIE);
		assertTrue(setCookie.startsWith(RememberMeCookies.COOKIE_NAME + "=series:token"), setCookie);
		assertTrue(setCookie.contains("Path=/api"), setCookie);
		assertTrue(setCookie.contains("Max-Age=1209600"), setCookie);
		assertTrue(setCookie.contains("HttpOnly"), setCookie);
		assertTrue(setCookie.contains("SameSite=Lax"), setCookie);
		assertTrue(!setCookie.contains("Secure"), setCookie);
	}

	@Test
	void HTTPS_요청이면_Secure_를_붙인다() {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setSecure(true);
		MockHttpServletResponse response = new MockHttpServletResponse();

		RememberMeCookies.write(request, response, "series:token", Duration.ofDays(1));

		assertTrue(response.getHeader(HttpHeaders.SET_COOKIE).contains("Secure"));
	}

	@Test
	void 지우면_빈_값과_유지_기간_0_으로_쓴다() {
		MockHttpServletResponse response = new MockHttpServletResponse();

		RememberMeCookies.clear(new MockHttpServletRequest(), response);

		String setCookie = response.getHeader(HttpHeaders.SET_COOKIE);
		assertTrue(setCookie.startsWith(RememberMeCookies.COOKIE_NAME + "=;"), setCookie);
		assertTrue(setCookie.contains("Max-Age=0"), setCookie);
	}
}
