package com.example.base.exception;

import java.util.List;

import com.example.base.utils.ExcelUtils.RowError;

import lombok.Getter;

/**
 * ExcelValidationException.java
 * @Description
 * <pre>
 *     엑셀 업로드 값 검증 실패 (400 EXCEL_VALIDATION_FAILED)
 *       - 첫 오류에서 멈추지 않고 모든 행의 오류를 모아 한 번에 알린다. (사용자가 파일을 한 번에 고칠 수 있도록)
 *       - ExceptionAdvice 가 오류마다 응답 errors[] 의 { row: 엑셀 행 번호, field: 열 이름, message: 내용 } 으로 바꾼다.
 *       - 메시지 인자 {0} 은 오류 건수다.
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
 * </pre>
 */
@Getter
public class ExcelValidationException extends BusinessException {

	private final transient List<RowError> errors;

	/**
	 * 엑셀 값 검증 실패 예외를 만든다. 오류 건수를 메시지 인자로 쓴다.
	 * @param errors 행·열별 오류 목록
	 */
	public ExcelValidationException(List<RowError> errors) {
		super(ErrorCode.EXCEL_VALIDATION_FAILED, errors.size());
		this.errors = List.copyOf(errors);
	}
}
