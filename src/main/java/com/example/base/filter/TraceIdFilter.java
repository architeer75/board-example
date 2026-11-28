package com.example.base.filter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * TraceIdFilter.java
 * @Description
 * <pre>
 *     요청 추적 ID(Trace ID) MDC 필터
 *       - HTTP 요청이 들어온 시점부터 응답할 때까지 같은 요청에서 남는 모든 로그에 하나의 Trace ID 를 붙인다.
 *         (logback 패턴의 %X{traceId}, logback-spring.xml 참고)
 *       - 요청 헤더 X-Correlation-Id 가 있으면(게이트웨이/클라이언트가 이미 발급) 그 값을 이어 쓰고,
 *         없으면 UUID 를 새로 만든다.
 *       - 응답 헤더 X-Correlation-Id 로 돌려주므로 오류 문의 시 이 값으로 서버 로그를 찾을 수 있다.
 *
 *     HandlerInterceptor 가 아니라 서블릿 필터인 이유
 *       - 인터셉터는 Spring Security 필터 체인을 모두 지난 뒤(DispatcherServlet 안)에서 실행된다.
 *         그러면 세션 만료 401(SessionAuthenticationEntryPoint) 같은 필터 단계 로그와
 *         정적 리소스 요청에는 Trace ID 가 붙지 않는다.
 *       - 그래서 가장 먼저 실행되도록 Ordered.HIGHEST_PRECEDENCE 로 등록한다. (Spring Security 는 -100)
 *
 *     주의
 *       - 외부에서 받은 값은 로그에 그대로 찍히므로 영문/숫자/._- 64자 이내만 받는다. (줄바꿈 등 로그 위조 방지)
 *       - Tomcat 의 오류 디스패치(/error)는 원래 요청의 필터 체인이 끝난 뒤 실행되므로
 *         요청 속성에 보관한 같은 ID 를 다시 MDC 에 넣는다.
 *       - MDC 는 스레드에 묶이므로 @Async 등 다른 스레드로 넘어가는 작업에는 따로 전달해야 한다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.09
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.09        iwlee               최초 생성
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * </pre>
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdFilter extends OncePerRequestFilter {

	/** 요청/응답 헤더 이름 */
	public static final String TRACE_ID_HEADER = "X-Correlation-Id";

	/** MDC 키 (logback 패턴 %X{traceId}) */
	public static final String MDC_KEY = "traceId";

	/** 오류/비동기 디스패치에서 같은 ID 를 이어 쓰기 위한 요청 속성 이름 */
	private static final String REQUEST_ATTRIBUTE = TraceIdFilter.class.getName() + ".TRACE_ID";

	/** 외부에서 받을 수 있는 Trace ID 형식 */
	private static final Pattern VALID_TRACE_ID = Pattern.compile("^[A-Za-z0-9._-]{1,64}$");

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
		throws ServletException, IOException {
		String traceId = resolveTraceId(request);
		request.setAttribute(REQUEST_ATTRIBUTE, traceId);
		MDC.put(MDC_KEY, traceId);
		// 응답 본문을 쓰기 전에 넣어야 하므로 체인 실행 전에 설정한다. (401 등 필터 단계 응답에도 붙는다)
		response.setHeader(TRACE_ID_HEADER, traceId);
		try {
			filterChain.doFilter(request, response);
		} finally {
			// 스레드 풀 재사용 시 다른 요청에 ID 가 남지 않도록 반드시 지운다.
			MDC.remove(MDC_KEY);
		}
	}

	/**
	 * 오류 페이지(/error) 처리 로그에도 같은 Trace ID 를 붙인다.
	 * @return false (오류 디스패치에도 같은 추적 ID 를 쓴다)
	 */
	@Override
	protected boolean shouldNotFilterErrorDispatch() {
		return false;
	}

	/**
	 * 비동기 요청의 재디스패치에도 같은 Trace ID 를 붙인다.
	 * @return false (비동기 디스패치에도 같은 추적 ID 를 쓴다)
	 */
	@Override
	protected boolean shouldNotFilterAsyncDispatch() {
		return false;
	}

	private String resolveTraceId(HttpServletRequest request) {
		// 오류/비동기 디스패치 : 처음 요청에서 정한 ID
		if (request.getAttribute(REQUEST_ATTRIBUTE) instanceof String existing) {
			return existing;
		}
		// 게이트웨이/클라이언트가 보낸 ID (형식이 맞을 때만)
		String header = request.getHeader(TRACE_ID_HEADER);
		if (header != null && VALID_TRACE_ID.matcher(header).matches()) {
			return header;
		}
		return UUID.randomUUID().toString();
	}
}
