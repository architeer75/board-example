package com.example.base.progress;

import java.io.IOException;
import java.io.UncheckedIOException;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletResponse;

/**
 * NdjsonProgressStream.java
 * @Description
 * <pre>
 *     진행 상황을 HTTP 응답 본문에 NDJSON(줄마다 JSON 하나, application/x-ndjson)으로 바로바로 보낸다.
 *       - 처리하는 요청 스레드에서 그대로 쓰므로 로그인 세션(SecurityContext), 트랜잭션, Trace ID 가 그대로 유지된다.
 *         (별도 스레드·작업 ID·폴링 API 없이 한 요청 안에서 진행 상황을 보여 준다)
 *       - 첫 이벤트를 보낼 때 응답을 시작(200, Content-Type)한다. 그 전에 난 오류는 평소처럼 ExceptionAdvice 가
 *         JSON 오류로 응답할 수 있으므로, 검증은 첫 이벤트 전에 끝낸다.
 *       - 응답을 시작한 뒤에는 상태 코드를 바꿀 수 없으므로 오류도 한 줄({"type":"error"})로 보낸다.
 *       - 브라우저 연결이 끊겨 쓰지 못하면 UncheckedIOException 을 던진다. (호출한 트랜잭션은 롤백된다)
 *
 *     보내는 줄
 *       {"type":"progress","processed":20,"total":100,"percent":20}
 *       {"type":"done","processed":100,"total":100,"percent":100}
 *       {"type":"error","code":"INTERNAL_ERROR","message":"..."}
 * </pre>
 * @Author iwlee
 * @Since 2026.11.11
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.11        iwlee               최초 생성
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * 2026.11.28        iwlee               isStarted Javadoc 에 return 태그 추가 (Checkstyle)
 * </pre>
 */
public class NdjsonProgressStream implements ProgressListener {

	public static final String CONTENT_TYPE = "application/x-ndjson;charset=UTF-8";

	private static final int PERCENT = 100;

	private final HttpServletResponse response;
	private final ObjectMapper objectMapper;
	private boolean started;

	/**
	 * 진행 상황을 NDJSON(한 줄에 JSON 하나)으로 응답에 쓰는 스트림을 만든다.
	 * @param response 진행 상황을 쓸 응답
	 * @param objectMapper 진행 상황을 JSON 으로 바꿀 때 쓴다
	 */
	public NdjsonProgressStream(HttpServletResponse response, ObjectMapper objectMapper) {
		this.response = response;
		this.objectMapper = objectMapper;
	}

	@Override
	public void onProgress(int processed, int total) {
		send(new Event("progress", processed, total, percent(processed, total), null, null));
	}

	/**
	 * 처리 완료를 알린다. ({@code {"type":"done", ...}})
	 * @param processed 처리한 건수
	 * @param total 전체 건수
	 */
	public void complete(int processed, int total) {
		send(new Event("done", processed, total, percent(processed, total), null, null));
	}

	/**
	 * 응답을 시작한 뒤에 난 오류를 알린다. ({@code {"type":"error", ...}})
	 * 응답 상태 코드는 이미 200 으로 보냈으므로 오류는 본문으로만 알린다.
	 * @param code 오류 코드 (ErrorCode 이름)
	 * @param message 오류 메시지
	 */
	public void fail(String code, String message) {
		send(new Event("error", null, null, null, code, message));
	}

	/**
	 * 응답을 시작했는지 반환한다.
	 * @return 응답을 시작했으면 true (이때는 오류도 fail 로 보내야 한다)
	 */
	public boolean isStarted() {
		return started;
	}

	static int percent(int processed, int total) {
		return total <= 0 ? PERCENT : (int)((long)processed * PERCENT / total);
	}

	private void send(Event event) {
		try {
			if (!started) {
				response.setStatus(HttpStatus.OK.value());
				response.setContentType(CONTENT_TYPE);
				response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
				// 앞단에 Nginx 가 있어도 모아 두지 않고 바로 보내게 한다.
				response.setHeader("X-Accel-Buffering", "no");
				started = true;
			}
			ServletOutputStream out = response.getOutputStream();
			out.write(objectMapper.writeValueAsBytes(event));
			out.write('\n');
			out.flush();
		} catch (IOException e) {
			throw new UncheckedIOException("진행 상황을 보내지 못했습니다. (브라우저 연결 끊김 등)", e);
		}
	}

	/** 진행 이벤트 한 줄 (값이 없는 항목은 빠진다) */
	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record Event(String type, Integer processed, Integer total, Integer percent, String code,
		String message) {
	}
}
