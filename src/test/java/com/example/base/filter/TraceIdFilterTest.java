package com.example.base.filter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * TraceIdFilterTest.java
 * @Description
 * <pre>
 *     요청 추적 ID 필터 단위 테스트
 *       - 형식이 맞는 X-Correlation-Id 는 그대로 쓰고, 없거나 틀리면 새로 만든다.
 *       - 체인이 도는 동안 MDC 에 넣고 끝나면 지운다.
 *       - 오류 디스패치에서는 처음 요청의 ID 를 이어 쓴다.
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
class TraceIdFilterTest {

	private final TraceIdFilter filter = new TraceIdFilter();

	@Test
	void 형식이_맞는_요청_헤더의_ID_를_응답_헤더와_MDC_에_쓰고_끝나면_MDC_를_비운다() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/board/v1/posts");
		request.addHeader(TraceIdFilter.TRACE_ID_HEADER, "gateway-123.abc_X");
		MockHttpServletResponse response = new MockHttpServletResponse();
		AtomicReference<String> mdcInChain = new AtomicReference<>();

		filter.doFilter(request, response, new MockFilterChain(new MdcCapturingServlet(mdcInChain)));

		assertEquals("gateway-123.abc_X", response.getHeader(TraceIdFilter.TRACE_ID_HEADER));
		assertEquals("gateway-123.abc_X", mdcInChain.get());
		assertNull(MDC.get(TraceIdFilter.MDC_KEY));
	}

	@Test
	void 형식이_틀린_요청_헤더는_버리고_새_ID_를_만든다() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/board/v1/posts");
		request.addHeader(TraceIdFilter.TRACE_ID_HEADER, "bad id\r\ninjected");
		MockHttpServletResponse response = new MockHttpServletResponse();

		filter.doFilter(request, response, new MockFilterChain());

		String traceId = response.getHeader(TraceIdFilter.TRACE_ID_HEADER);
		assertNotEquals("bad id\r\ninjected", traceId);
		assertTrue(traceId.matches("[0-9a-f-]{36}"), traceId);
	}

	@Test
	void 오류_디스패치에서는_처음_요청의_ID_를_이어_쓴다() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/board/v1/posts");
		MockHttpServletResponse response = new MockHttpServletResponse();
		filter.doFilter(request, response, new MockFilterChain());
		String first = response.getHeader(TraceIdFilter.TRACE_ID_HEADER);

		request.setDispatcherType(DispatcherType.ERROR);
		request.removeAttribute(TraceIdFilter.class.getName() + ".FILTERED");
		MockHttpServletResponse errorResponse = new MockHttpServletResponse();
		filter.doFilter(request, errorResponse, new MockFilterChain());

		assertEquals(first, errorResponse.getHeader(TraceIdFilter.TRACE_ID_HEADER));
	}

	/** 체인 안에서 MDC 의 추적 ID 를 기록하는 서블릿 */
	private static final class MdcCapturingServlet extends HttpServlet {

		private final transient AtomicReference<String> captured;

		private MdcCapturingServlet(AtomicReference<String> captured) {
			this.captured = captured;
		}

		@Override
		protected void service(HttpServletRequest request, HttpServletResponse response) {
			captured.set(MDC.get(TraceIdFilter.MDC_KEY));
		}
	}
}
