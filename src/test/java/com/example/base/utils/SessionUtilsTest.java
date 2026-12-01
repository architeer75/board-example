package com.example.base.utils;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * SessionUtilsTest.java
 * @Description
 * <pre>
 *     로그인 세션 유틸리티 테스트
 *       - endSession : 세션 무효화와 SecurityContext 정리를 함께 한다.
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
class SessionUtilsTest {

	@AfterEach
	void clearContext() {
		SecurityContextHolder.clearContext();
	}

	@Test
	void 세션을_끝내면_세션과_인증_정보가_모두_사라진다() {
		MockHttpServletRequest request = new MockHttpServletRequest();
		MockHttpSession session = new MockHttpSession();
		request.setSession(session);
		SecurityContextHolder.getContext().setAuthentication(
			new UsernamePasswordAuthenticationToken("system", null, List.of()));

		SessionUtils.endSession(request);

		assertTrue(session.isInvalid());
		assertNull(SecurityContextHolder.getContext().getAuthentication());
	}

	@Test
	void 세션이_없어도_오류_없이_인증_정보를_비운다() {
		MockHttpServletRequest request = new MockHttpServletRequest();
		SecurityContextHolder.getContext().setAuthentication(
			new UsernamePasswordAuthenticationToken("system", null, List.of()));

		SessionUtils.endSession(request);

		assertNull(request.getSession(false));
		assertNull(SecurityContextHolder.getContext().getAuthentication());
	}
}
