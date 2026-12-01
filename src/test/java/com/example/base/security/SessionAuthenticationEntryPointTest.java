package com.example.base.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.web.servlet.i18n.FixedLocaleResolver;

import com.example.base.config.TestMessageSources;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * SessionAuthenticationEntryPointTest.java
 * @Description
 * <pre>
 *     로그인 세션이 없는 요청의 401 JSON 응답 단위 테스트
 *       - 세션 ID 를 보냈는데 유효하지 않으면 SESSION_EXPIRED, 아니면 LOGIN_REQUIRED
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
class SessionAuthenticationEntryPointTest {

	private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
	private final SessionAuthenticationEntryPoint entryPoint = new SessionAuthenticationEntryPoint(objectMapper,
		TestMessageSources.messageSource(), new FixedLocaleResolver(Locale.KOREAN));

	private JsonNode commence(MockHttpServletRequest request, MockHttpServletResponse response) throws Exception {
		entryPoint.commence(request, response, new InsufficientAuthenticationException("no session"));
		return objectMapper.readTree(response.getContentAsByteArray());
	}

	@Test
	void 세션_ID_가_없으면_401_LOGIN_REQUIRED_JSON_으로_응답한다() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/board/v1/posts");
		MockHttpServletResponse response = new MockHttpServletResponse();

		JsonNode body = commence(request, response);

		assertEquals(401, response.getStatus());
		assertTrue(response.getContentType().startsWith("application/json"));
		assertEquals("LOGIN_REQUIRED", body.get("code").asText());
		assertEquals("/api/board/v1/posts", body.get("path").asText());
		assertTrue(!body.get("message").asText().isBlank());
	}

	@Test
	void 유효하지_않은_세션_ID_를_보내면_SESSION_EXPIRED_로_응답한다() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/board/v1/posts");
		request.setRequestedSessionId("expired-session-id");
		request.setRequestedSessionIdValid(false);
		MockHttpServletResponse response = new MockHttpServletResponse();

		JsonNode body = commence(request, response);

		assertEquals(401, response.getStatus());
		assertEquals("SESSION_EXPIRED", body.get("code").asText());
	}
}
