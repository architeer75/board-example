package com.example.base.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.http.ContentDisposition;

/**
 * HttpUtilsTest.java
 * @Description
 * <pre>
 *     HTTP 요청·응답 유틸리티 테스트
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
class HttpUtilsTest {

	@Test
	void 한글_파일_이름도_UTF8_로_인코딩해_내려받게_한다() {
		String header = HttpUtils.attachment("가나다 목록.xlsx");

		assertTrue(header.startsWith("attachment"), header);
		// RFC 5987 형식 (공백은 %20, 한글은 UTF-8 바이트를 %XX 로)
		assertTrue(header.contains("filename*=UTF-8''%EA%B0%80%EB%82%98%EB%8B%A4%20%EB%AA%A9%EB%A1%9D.xlsx"), header);
		assertEquals("가나다 목록.xlsx", ContentDisposition.parse(header).getFilename());
	}

	@Test
	void 따옴표가_든_파일_이름도_헤더를_깨뜨리지_않는다() {
		String header = HttpUtils.attachment("a\"; filename=evil.exe");

		assertEquals("a\"; filename=evil.exe", ContentDisposition.parse(header).getFilename());
	}

	@Test
	void 상태_코드를_로그_문구로_바꾼다() {
		assertEquals("200 OK", HttpUtils.statusText(200));
		assertEquals("404 NOT_FOUND", HttpUtils.statusText(404));
		assertEquals("299", HttpUtils.statusText(299));
	}
}
