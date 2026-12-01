package com.example.base.filter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import com.example.base.domain.UserSessionVo;
import com.example.base.security.RememberMeCookies;
import com.example.base.service.LoginTokenService;
import com.example.base.service.LoginTokenService.AutoLogin;

import jakarta.servlet.http.Cookie;

/**
 * RememberMeFilterTest.java
 * @Description
 * <pre>
 *     자동 로그인 필터 단위 테스트
 *       - 대상 : 자동 로그인을 쓰고, /api/** 이고, 로그인·로그아웃·CORS 사전 요청이 아닌 요청
 *       - 쿠키가 있고 세션이 없으면 자동 로그인 → 성공하면 세션을 만들고 바뀐 쿠키를 쓴다. 실패하면 쿠키를 지운다.
 *       - 자동 로그인 중 오류가 나도 로그인하지 않은 상태로 요청을 계속 처리한다.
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
class RememberMeFilterTest {

	private static final String COOKIE_VALUE = "series:token";

	private final LoginTokenService loginTokenService = mock(LoginTokenService.class);
	private final RememberMeFilter filter = new RememberMeFilter(loginTokenService);

	private MockHttpServletRequest request;
	private MockHttpServletResponse response;
	private MockFilterChain chain;

	@BeforeEach
	void setUp() {
		when(loginTokenService.isEnabled()).thenReturn(true);
		when(loginTokenService.validity()).thenReturn(Duration.ofDays(14));
		request = new MockHttpServletRequest("GET", "/api/board/v1/posts");
		request.setCookies(new Cookie(RememberMeCookies.COOKIE_NAME, COOKIE_VALUE));
		request.addHeader(HttpHeaders.USER_AGENT, "JUnit");
		response = new MockHttpServletResponse();
		chain = new MockFilterChain();
	}

	private static UserSessionVo user() {
		return UserSessionVo.builder().userId("user1").userName("사용자1").userRole("USER").autoLogin(true).build();
	}

	@Test
	void 자동_로그인에_성공하면_세션을_만들고_바뀐_쿠키를_쓴다() throws Exception {
		UserSessionVo userSessionVo = user();
		when(loginTokenService.autoLogin(COOKIE_VALUE, "127.0.0.1", "JUnit"))
			.thenReturn(Optional.of(new AutoLogin(userSessionVo, "series:newToken")));

		filter.doFilter(request, response, chain);

		assertSame(userSessionVo, request.getSession(false).getAttribute(UserSessionVo.SESSION_KEY));
		assertTrue(response.getHeader(HttpHeaders.SET_COOKIE).contains("series:newToken"));
		assertNotNull(chain.getRequest());
	}

	@Test
	void 직전_토큰으로_자동_로그인하면_세션만_만들고_쿠키는_그대로_둔다() throws Exception {
		when(loginTokenService.autoLogin(anyString(), any(), any()))
			.thenReturn(Optional.of(new AutoLogin(user(), null)));

		filter.doFilter(request, response, chain);

		assertNotNull(request.getSession(false));
		assertNull(response.getHeader(HttpHeaders.SET_COOKIE));
	}

	@Test
	void 자동_로그인에_실패하면_쿠키를_지운다() throws Exception {
		when(loginTokenService.autoLogin(anyString(), any(), any())).thenReturn(Optional.empty());

		filter.doFilter(request, response, chain);

		assertNull(request.getSession(false));
		assertTrue(response.getHeader(HttpHeaders.SET_COOKIE).contains("Max-Age=0"));
		assertNotNull(chain.getRequest());
	}

	@Test
	void 자동_로그인_중_오류가_나도_요청을_계속_처리한다() throws Exception {
		when(loginTokenService.autoLogin(anyString(), any(), any())).thenThrow(new IllegalStateException("DB 오류"));

		filter.doFilter(request, response, chain);

		assertNull(request.getSession(false));
		assertNotNull(chain.getRequest());
	}

	@Test
	void 이미_로그인_세션이_있으면_자동_로그인하지_않는다() throws Exception {
		request.getSession(true).setAttribute(UserSessionVo.SESSION_KEY, user());

		filter.doFilter(request, response, chain);

		verify(loginTokenService, never()).autoLogin(anyString(), any(), any());
		assertNotNull(chain.getRequest());
	}

	@Test
	void 쿠키가_없으면_자동_로그인하지_않는다() throws Exception {
		request.setCookies();

		filter.doFilter(request, response, chain);

		verify(loginTokenService, never()).autoLogin(any(), any(), any());
	}

	@Test
	void 로그인_API_와_api_밖의_경로와_CORS_사전_요청은_건너뛴다() throws Exception {
		assertSkipped(new MockHttpServletRequest("POST", "/api/auth/v1/login"));
		assertSkipped(new MockHttpServletRequest("GET", "/index.html"));

		MockHttpServletRequest preflight = new MockHttpServletRequest("OPTIONS", "/api/board/v1/posts");
		preflight.addHeader(HttpHeaders.ORIGIN, "http://localhost:9090");
		preflight.addHeader(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET");
		assertSkipped(preflight);
	}

	@Test
	void 자동_로그인을_쓰지_않으면_건너뛴다() throws Exception {
		when(loginTokenService.isEnabled()).thenReturn(false);

		assertSkipped(request);
	}

	private void assertSkipped(MockHttpServletRequest skippedRequest) throws Exception {
		skippedRequest.setCookies(new Cookie(RememberMeCookies.COOKIE_NAME, COOKIE_VALUE));
		MockFilterChain skippedChain = new MockFilterChain();

		filter.doFilter(skippedRequest, new MockHttpServletResponse(), skippedChain);

		verify(loginTokenService, never()).autoLogin(any(), any(), any());
		assertEquals(skippedRequest, skippedChain.getRequest());
	}
}
