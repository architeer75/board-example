package com.example.base.aop;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.context.support.MessageSourceAccessor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import com.example.base.domain.ApiErrorResponse;
import com.example.base.domain.ApiErrorResponse.ValidationError;
import com.example.base.exception.BusinessException;
import com.example.base.exception.ErrorCode;
import com.example.base.exception.ExcelValidationException;
import com.example.base.properties.BoardFileProperties;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * ExceptionAdvice.java
 * @Description
 * <pre>
 *     전역 에러 처리 Advice
 *       - 응답 message 는 메시지소스의 ErrorCode.getMessageKey() 를 요청 언어로 조회한 값이다.
 *       - 검증 오류(errors[].message)는 Bean Validation 이 같은 메시지소스로 만든다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.02
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.02        iwlee               최초 생성
 * 2026.11.07        iwlee               첨부 파일(멀티파트) 오류 처리 추가
 * 2026.11.08        iwlee               오류 메시지를 메시지소스에서 요청 언어(Accept-Language)로 조회
 * 2026.11.11        iwlee               엑셀 업로드 값 검증 오류(행·열별 목록) 처리 추가
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * 2026.11.26        iwlee               설정 클래스 패키지 변경 (base.config → base.properties)
 * 2026.11.28        iwlee               오류 응답 생성 메서드 Javadoc 요약·param 태그 보완 (Checkstyle)
 * </pre>
 */
@Slf4j
@RestControllerAdvice
@RequiredArgsConstructor
public class ExceptionAdvice {

	private final BoardFileProperties fileProperties;
	private final MessageSourceAccessor messageSourceAccessor;

	/**
	 * 업무 예외를 오류 코드의 HTTP 상태와 메시지로 응답한다.
	 * @param ex 업무 예외 (오류 코드와 메시지 인자를 담는다)
	 * @param request 요청 (오류 응답의 경로)
	 * @return 오류 응답
	 */
	@ExceptionHandler(BusinessException.class)
	public ResponseEntity<ApiErrorResponse> handleBusinessException(
		BusinessException ex, HttpServletRequest request) {
		log.warn("BusinessException [{}] {}", ex.getErrorCode(), ex.getMessage());
		return response(ex.getErrorCode(), request, null, ex.getMessageArgs());
	}

	/**
	 * 엑셀 업로드 값 검증 실패를 행·열별 오류 목록으로 응답한다.
	 * 오류는 {@code errors[] { row, field(열 이름), message }} 로 내려 준다.
	 * @param ex 엑셀 값 검증 예외 (행·열별 오류 목록)
	 * @param request 요청 (오류 응답의 경로)
	 * @return 400 EXCEL_VALIDATION_FAILED 오류 응답
	 */
	@ExceptionHandler(ExcelValidationException.class)
	public ResponseEntity<ApiErrorResponse> handleExcelValidation(
		ExcelValidationException ex, HttpServletRequest request) {
		log.warn("ExcelValidationException {}건", ex.getErrors().size());
		List<ValidationError> errors = ex.getErrors().stream()
			.map(e -> new ValidationError(e.row(), e.column(), messageSourceAccessor.getMessage(e.message())))
			.toList();
		return response(ex.getErrorCode(), request, errors, ex.getMessageArgs());
	}

	/**
	 * 요청 본문과 요청 파라미터의 입력값 검증 실패를 칸별 오류 목록으로 응답한다.
	 * {@code @RequestBody} 검증 실패(MethodArgumentNotValidException)와
	 * {@code @ModelAttribute} 검증 실패(BindException)를 함께 처리한다.
	 * @param ex 검증 실패 예외 (칸별 오류)
	 * @param request 요청 (오류 응답의 경로)
	 * @return 400 INVALID_INPUT 오류 응답
	 */
	@ExceptionHandler(BindException.class)
	public ResponseEntity<ApiErrorResponse> handleBindException(
		BindException ex, HttpServletRequest request) {
		List<ValidationError> errors = ex.getBindingResult().getFieldErrors().stream()
			.map(fe -> new ValidationError(fe.getField(), fe.getDefaultMessage()))
			.toList();
		return response(ErrorCode.INVALID_INPUT, request, errors);
	}

	/**
	 * 메서드 파라미터 제약 검증 실패를 칸별 오류 목록으로 응답한다.
	 * @param ex 제약 위반 예외 (위반한 속성 경로와 메시지)
	 * @param request 요청 (오류 응답의 경로)
	 * @return 400 INVALID_INPUT 오류 응답
	 */
	@ExceptionHandler(ConstraintViolationException.class)
	public ResponseEntity<ApiErrorResponse> handleConstraintViolation(
		ConstraintViolationException ex, HttpServletRequest request) {
		List<ValidationError> errors = ex.getConstraintViolations().stream()
			.map(v -> new ValidationError(v.getPropertyPath().toString(), v.getMessage()))
			.toList();
		return response(ErrorCode.INVALID_INPUT, request, errors);
	}

	/**
	 * 읽을 수 없는 본문, 형식이 틀린 파라미터, 빠진 파라미터·파트를 잘못된 요청으로 응답한다.
	 * @param ex 요청 해석 예외
	 * @param request 요청 (오류 응답의 경로)
	 * @return 400 INVALID_INPUT 오류 응답
	 */
	@ExceptionHandler({
		HttpMessageNotReadableException.class,
		MethodArgumentTypeMismatchException.class,
		MissingServletRequestParameterException.class,
		MissingServletRequestPartException.class})
	public ResponseEntity<ApiErrorResponse> handleBadRequest(Exception ex, HttpServletRequest request) {
		log.warn("잘못된 요청: {}", ex.getMessage());
		return response(ErrorCode.INVALID_INPUT, request, null);
	}

	/**
	 * 지원하지 않는 HTTP 메서드로 들어온 요청에 응답한다.
	 * @param ex 지원하지 않는 메서드 예외
	 * @param request 요청 (오류 응답의 경로)
	 * @return 405 METHOD_NOT_ALLOWED 오류 응답
	 */
	@ExceptionHandler(HttpRequestMethodNotSupportedException.class)
	public ResponseEntity<ApiErrorResponse> handleMethodNotSupported(
		HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
		return response(ErrorCode.METHOD_NOT_ALLOWED, request, null);
	}

	/**
	 * 지원하지 않는 Content-Type 으로 들어온 요청에 응답한다.
	 * 댓글 API 에 multipart(파일 첨부)로 요청하는 경우 등이다.
	 * @param ex 지원하지 않는 미디어 타입 예외
	 * @param request 요청 (오류 응답의 경로)
	 * @return 415 UNSUPPORTED_MEDIA_TYPE 오류 응답
	 */
	@ExceptionHandler(HttpMediaTypeNotSupportedException.class)
	public ResponseEntity<ApiErrorResponse> handleMediaTypeNotSupported(
		HttpMediaTypeNotSupportedException ex, HttpServletRequest request) {
		log.warn("지원하지 않는 Content-Type: {}", ex.getContentType());
		return response(ErrorCode.UNSUPPORTED_MEDIA_TYPE, request, null);
	}

	/**
	 * 첨부 파일이 업로드 한도를 넘은 요청에 응답한다.
	 * 한도는 {@code spring.servlet.multipart.max-file-size}(= {@code board.file.max-size})다.
	 * @param ex 업로드 크기 초과 예외
	 * @param request 요청 (오류 응답의 경로)
	 * @return 413 FILE_SIZE_EXCEEDED 오류 응답
	 */
	@ExceptionHandler(MaxUploadSizeExceededException.class)
	public ResponseEntity<ApiErrorResponse> handleMaxUploadSize(
		MaxUploadSizeExceededException ex, HttpServletRequest request) {
		log.warn("MaxUploadSizeExceeded: {}", ex.getMessage());
		return response(ErrorCode.FILE_SIZE_EXCEEDED, request, null, fileProperties.maxSizeText());
	}

	/**
	 * 손상된 multipart 요청에 응답한다.
	 * @param ex multipart 해석 예외
	 * @param request 요청 (오류 응답의 경로)
	 * @return 400 INVALID_INPUT 오류 응답
	 */
	@ExceptionHandler(MultipartException.class)
	public ResponseEntity<ApiErrorResponse> handleMultipart(MultipartException ex, HttpServletRequest request) {
		log.warn("multipart 요청 오류: {}", ex.getMessage());
		return response(ErrorCode.INVALID_INPUT, request, null);
	}

	/**
	 * 없는 경로(정적 리소스 포함)로 들어온 요청에 응답한다.
	 * @param ex 리소스 없음 예외
	 * @param request 요청 (오류 응답의 경로)
	 * @return 404 RESOURCE_NOT_FOUND 오류 응답
	 */
	@ExceptionHandler(NoResourceFoundException.class)
	public ResponseEntity<ApiErrorResponse> handleNoResource(
		NoResourceFoundException ex, HttpServletRequest request) {
		return response(ErrorCode.RESOURCE_NOT_FOUND, request, null);
	}

	/**
	 * 동시 요청 등으로 DB 무결성 제약(FK 등)에 걸린 요청에 응답한다.
	 * @param ex 데이터 무결성 위반 예외
	 * @param request 요청 (오류 응답의 경로)
	 * @return 409 DATA_CONFLICT 오류 응답
	 */
	@ExceptionHandler(DataIntegrityViolationException.class)
	public ResponseEntity<ApiErrorResponse> handleDataIntegrity(
		DataIntegrityViolationException ex, HttpServletRequest request) {
		log.warn("DataIntegrityViolation: {}", ex.getMostSpecificCause().getMessage());
		return response(ErrorCode.DATA_CONFLICT, request, null);
	}

	/**
	 * 처리하지 못한 모든 예외를 서버 오류로 응답한다. 예외 내용은 로그에만 남기고 응답에는 넣지 않는다.
	 * @param ex 처리하지 못한 예외
	 * @param request 요청 (오류 응답의 경로)
	 * @return 500 INTERNAL_ERROR 오류 응답
	 */
	@ExceptionHandler(Exception.class)
	public ResponseEntity<ApiErrorResponse> handleException(Exception ex, HttpServletRequest request) {
		log.error("처리하지 못한 예외", ex);
		return response(ErrorCode.INTERNAL_ERROR, request, null);
	}

	/**
	 * 오류 코드와 메시지로 오류 응답을 만든다.
	 * @param errorCode   오류 코드 (HTTP 상태와 메시지 키)
	 * @param request     현재 요청
	 * @param errors      칸별 오류 목록 (없으면 null)
	 * @param messageArgs 메시지의 {0}, {1} ... 에 들어갈 값.
	 *                    언어는 LocaleResolver 가 요청마다 정한 LocaleContextHolder 의 Locale 을 따른다.
	 * @return 오류 코드의 HTTP 상태와 ApiErrorResponse 본문
	 */
	private ResponseEntity<ApiErrorResponse> response(ErrorCode errorCode, HttpServletRequest request,
		List<ValidationError> errors, Object... messageArgs) {
		ApiErrorResponse body = ApiErrorResponse.builder()
			.status(errorCode.getStatus().value())
			.code(errorCode.name())
			.message(messageSourceAccessor.getMessage(errorCode.getMessageKey(), messageArgs))
			.path(request.getRequestURI())
			.errors(errors)
			.timestamp(LocalDateTime.now())
			.build();
		return ResponseEntity.status(errorCode.getStatus()).body(body);
	}
}
