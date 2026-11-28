package com.example.base.progress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.UnsupportedEncodingException;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;

import com.fasterxml.jackson.databind.json.JsonMapper;

/**
 * NdjsonProgressStreamTest.java
 * @Description
 * <pre>
 *     진행 상황 NDJSON 스트림 테스트
 * </pre>
 * @Author iwlee
 * @Since 2026.11.11
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.11        iwlee               최초 생성
 * </pre>
 */
class NdjsonProgressStreamTest {

	private final MockHttpServletResponse response = new MockHttpServletResponse();
	private final NdjsonProgressStream stream = new NdjsonProgressStream(response, JsonMapper.builder().build());

	private List<String> lines() throws UnsupportedEncodingException {
		return List.of(response.getContentAsString().split("\n"));
	}

	@Test
	void 첫_이벤트를_보낼_때_응답을_시작하고_줄마다_바로_보낸다() throws UnsupportedEncodingException {
		assertFalse(stream.isStarted());

		stream.onProgress(0, 3);

		assertTrue(stream.isStarted());
		assertTrue(response.isCommitted(), "한 줄씩 flush 해서 바로 보낸다");
		assertEquals(NdjsonProgressStream.CONTENT_TYPE, response.getContentType());
		assertEquals("no-store", response.getHeader("Cache-Control"));

		stream.onProgress(2, 3);
		stream.complete(3, 3);

		assertEquals(List.of(
			"{\"type\":\"progress\",\"processed\":0,\"total\":3,\"percent\":0}",
			"{\"type\":\"progress\",\"processed\":2,\"total\":3,\"percent\":66}",
			"{\"type\":\"done\",\"processed\":3,\"total\":3,\"percent\":100}"), lines());
	}

	@Test
	void 오류는_코드와_메시지만_보낸다() throws UnsupportedEncodingException {
		stream.onProgress(0, 1);
		stream.fail("INTERNAL_ERROR", "서버 처리 중 오류가 발생했습니다.");

		assertEquals("{\"type\":\"error\",\"code\":\"INTERNAL_ERROR\",\"message\":\"서버 처리 중 오류가 발생했습니다.\"}",
			lines().get(1));
	}

	@Test
	void 진행률은_내림하고_전체가_0이면_100() {
		assertEquals(99, NdjsonProgressStream.percent(99, 100));
		assertEquals(33, NdjsonProgressStream.percent(1, 3));
		assertEquals(100, NdjsonProgressStream.percent(0, 0));
	}
}
