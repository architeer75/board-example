package com.example.base.domain;

import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.Builder;
import lombok.Getter;

/**
 * ApiErrorResponse.java
 * @Description
 * <pre>
 *     REST API 공통 오류 응답
 * </pre>
 * @Author iwlee
 * @Since 2026.11.02
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.02        iwlee               최초 생성
 * 2026.11.11        iwlee               검증 오류에 엑셀 행 번호(row) 추가 (엑셀 업로드)
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * </pre>
 */
@Getter
@Builder
public class ApiErrorResponse {

	private final int status;
	private final String code;
	private final String message;
	private final String path;
	private final List<ValidationError> errors;

	@JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
	private final LocalDateTime timestamp;

	/**
	 * 입력값 검증 오류 항목
	 * @param row     엑셀 업로드 오류의 엑셀 행 번호 (그 밖의 오류는 null 이며 응답에서 빠진다)
	 * @param field   필드 이름 (엑셀 업로드는 열 이름)
	 * @param message 오류 내용
	 */
	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record ValidationError(Integer row, String field, String message) {

		/**
		 * 행 번호 없이 칸별 오류를 만든다. (화면 입력값 검증용, 엑셀 행 오류는 행 번호를 함께 쓴다)
		 * @param field 오류가 난 칸 이름
		 * @param message 오류 메시지
		 */
		public ValidationError(String field, String message) {
			this(null, field, message);
		}
	}
}
