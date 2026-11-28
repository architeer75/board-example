package com.example.base.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import org.springframework.context.MessageSource;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.web.servlet.LocaleResolver;

import com.example.base.domain.ApiErrorResponse;
import com.example.base.exception.ErrorCode;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * SessionAuthenticationEntryPoint.java
 * @Description
 * <pre>
 *     로그인 세션 없이 보호된 API 를 호출한 경우의 401 응답
 *       - 브라우저가 세션 쿠키(JSESSIONID)를 보냈는데 서버에 그 세션이 없으면 SESSION_EXPIRED
 *         (세션 타임아웃, 서버 재기동, 다른 곳에서 로그아웃 등)
 *       - 세션 쿠키 자체가 없으면 LOGIN_REQUIRED
 *       - 프론트엔드는 401 을 받으면 응답 message 를 보여 주며 로그인 화면으로 이동한다.
 *       - 필터 단계라 DispatcherServlet 의 LocaleResolver 가 아직 적용되지 않았으므로 직접 언어를 정한다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.28
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.28        iwlee               최초 생성
 * </pre>
 */
@Slf4j
@RequiredArgsConstructor
public class SessionAuthenticationEntryPoint implements AuthenticationEntryPoint {

	private final ObjectMapper objectMapper;
	private final MessageSource messageSource;
	private final LocaleResolver localeResolver;

	@Override
	public void commence(HttpServletRequest request, HttpServletResponse response,
		AuthenticationException authException) throws IOException {
		boolean expired = request.getRequestedSessionId() != null && !request.isRequestedSessionIdValid();
		ErrorCode errorCode = expired ? ErrorCode.SESSION_EXPIRED : ErrorCode.LOGIN_REQUIRED;
		log.info("{} {} -> {} ({})", request.getMethod(), request.getRequestURI(),
			errorCode.getStatus().value(), errorCode);

		ApiErrorResponse body = ApiErrorResponse.builder()
			.status(errorCode.getStatus().value())
			.code(errorCode.name())
			.message(messageSource.getMessage(errorCode.getMessageKey(), null, localeResolver.resolveLocale(request)))
			.path(request.getRequestURI())
			.timestamp(LocalDateTime.now())
			.build();

		response.setStatus(errorCode.getStatus().value());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		objectMapper.writeValue(response.getOutputStream(), body);
	}
}
