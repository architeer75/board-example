package com.example.base.utils;

import java.nio.charset.StandardCharsets;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpStatus;

/**
 * HttpUtils.java
 * @Description
 * <pre>
 *     HTTP 요청·응답 유틸리티
 *       - attachment : 파일 다운로드 응답의 Content-Disposition 헤더 값
 *       - statusText : 로그에 남길 상태 코드 문구 (200 → "200 OK")
 * </pre>
 * @Author iwlee
 * @Since 2026.12.01
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.12.01        iwlee               최초 생성 (BoardController·ExcelUtils·HttpInterceptor 에서 분리)
 * </pre>
 */
public final class HttpUtils {

	private HttpUtils() {
	}

	/**
	 * 파일을 내려받게 하는 Content-Disposition 헤더 값을 만든다.
	 * 한글 등 ASCII 가 아닌 파일 이름은 RFC 5987 형식(filename*=UTF-8''...)으로 함께 넣어 브라우저에서 깨지지 않게 한다.
	 * 따옴표·역슬래시 같은 특수 문자는 Spring 이 이스케이프하므로 헤더 주입이 생기지 않는다.
	 * @param fileName 내려받을 파일 이름
	 * @return Content-Disposition 헤더 값 (예: {@code attachment; filename="..."; filename*=UTF-8''...})
	 */
	public static String attachment(String fileName) {
		return ContentDisposition.attachment()
			.filename(fileName, StandardCharsets.UTF_8)
			.build()
			.toString();
	}

	/**
	 * HTTP 상태 코드를 로그용 문구로 바꾼다.
	 * @param status HTTP 상태 코드
	 * @return "200 OK" 형식, 표준에 없는 코드는 숫자만 (예: "299")
	 */
	public static String statusText(int status) {
		HttpStatus httpStatus = HttpStatus.resolve(status);
		return httpStatus == null ? String.valueOf(status) : httpStatus.toString();
	}
}
