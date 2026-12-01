package com.example.base.interceptor;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.example.base.domain.UserSessionVo;

/**
 * HttpInterceptorTest.java
 * @Description
 * <pre>
 *     요청·응답 로그 인터셉터 단위 테스트
 *       - 로그만 남기므로 요청을 막지 않고(preHandle true), 사용자·화면 ID·세션 상태와 관계없이 오류 없이 끝나는지 본다.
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
class HttpInterceptorTest {

	private final HttpInterceptor interceptor = new HttpInterceptor();

	@AfterEach
	void clearContext() {
		SecurityContextHolder.clearContext();
	}

	private void handle(MockHttpServletRequest request, Exception ex) {
		MockHttpServletResponse response = new MockHttpServletResponse();
		assertTrue(interceptor.preHandle(request, response, new Object()));
		response.setStatus(200);
		interceptor.afterCompletion(request, response, new Object(), ex);
	}

	@Test
	void 인증된_사용자와_화면_ID_를_남기고_요청을_계속_처리한다() {
		UserSessionVo userSessionVo = UserSessionVo.builder().userId("user1").build();
		SecurityContextHolder.getContext().setAuthentication(
			UsernamePasswordAuthenticationToken.authenticated(userSessionVo, null, List.of()));
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/board/v1/posts");
		request.addHeader(HttpInterceptor.SCREEN_ID_HEADER, "BOARD-LIST");

		handle(request, null);
	}

	@Test
	void 로그인_API_처럼_요청_중에_만든_세션의_사용자도_찾는다() {
		MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/v1/login");
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(UserSessionVo.SESSION_KEY, UserSessionVo.builder().userId("user1").build());
		request.setSession(session);
		request.addHeader(HttpInterceptor.SCREEN_ID_HEADER, "잘못된 화면 ID!");

		handle(request, new IllegalStateException("처리하지 못한 예외"));
	}

	@Test
	void 세션이_없거나_무효화되었거나_다른_객체여도_오류가_없다() {
		handle(new MockHttpServletRequest("GET", "/api/board/v1/posts"), null);

		MockHttpServletRequest blankScreen = new MockHttpServletRequest("GET", "/api/board/v1/posts");
		blankScreen.addHeader(HttpInterceptor.SCREEN_ID_HEADER, " ");
		MockHttpSession otherObject = new MockHttpSession();
		otherObject.setAttribute(UserSessionVo.SESSION_KEY, "not a user");
		blankScreen.setSession(otherObject);
		handle(blankScreen, null);

		MockHttpServletRequest invalidated = new MockHttpServletRequest("POST", "/api/auth/v1/logout");
		MockHttpSession session = new MockHttpSession();
		session.invalidate();
		invalidated.setSession(session);
		handle(invalidated, null);
	}

	@Test
	void preHandle_없이_끝난_요청도_오류가_없다() {
		MockHttpServletResponse response = new MockHttpServletResponse();

		interceptor.afterCompletion(new MockHttpServletRequest("GET", "/api/x"), response, new Object(), null);
	}
}
