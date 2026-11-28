package com.example.base.domain;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * ApiResponse.java
 * @Description
 * <pre>
 *     REST API 공통 성공 응답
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
@Getter
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public class ApiResponse<T> {

	private final boolean success;
	private final String message;
	private final T data;

	/**
	 * 데이터를 담은 성공 응답을 만든다.
	 * @param <T> 응답 데이터 타입
	 * @param data 응답 데이터
	 * @return 성공 응답
	 */
	public static <T> ApiResponse<T> ok(T data) {
		return new ApiResponse<>(true, "OK", data);
	}

	/**
	 * 데이터 없는 성공 응답을 만든다. (삭제·로그아웃 등)
	 * @return 성공 응답 (data 는 null)
	 */
	public static ApiResponse<Void> ok() {
		return new ApiResponse<>(true, "OK", null);
	}
}
