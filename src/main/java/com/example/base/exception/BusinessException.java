package com.example.base.exception;

import java.util.Arrays;

import lombok.Getter;

/**
 * BusinessException.java
 * @Description
 * <pre>
 *     업무 규칙 위반 예외
 *       - 사용자에게 보여줄 메시지는 ExceptionAdvice 가 요청 언어(Accept-Language)에 맞춰
 *         메시지소스의 errorCode.getMessageKey() 와 messageArgs 로 만든다.
 *       - getMessage() 는 로그용이며 "코드명 [인자...]" 형태다.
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
public class BusinessException extends RuntimeException {

	private final ErrorCode errorCode;
	private final Object[] messageArgs;

	/**
	 * 오류 코드와 메시지 인자로 업무 예외를 만든다.
	 * @param errorCode   오류 코드
	 * @param messageArgs 메시지의 {0}, {1} ... 에 들어갈 값 (설정값 등 상황에 따라 달라지는 내용)
	 */
	public BusinessException(ErrorCode errorCode, Object... messageArgs) {
		super(messageArgs.length == 0 ? errorCode.name() : errorCode.name() + " " + Arrays.toString(messageArgs));
		this.errorCode = errorCode;
		this.messageArgs = messageArgs;
	}
}
