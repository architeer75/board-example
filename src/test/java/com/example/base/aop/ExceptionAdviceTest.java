package com.example.base.aop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import com.example.base.config.TestMessageSources;
import com.example.base.domain.ApiErrorResponse;
import com.example.base.properties.BoardFileProperties;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.Size;

/**
 * ExceptionAdviceTest.java
 * @Description
 * <pre>
 *     전역 예외 처리 단위 테스트 (컨트롤러 테스트에서 다루지 않는 예외)
 *       - 예외마다 오류 코드의 HTTP 상태·코드·메시지·요청 경로로 응답하고, 서버 오류 내용은 응답에 넣지 않는다.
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
class ExceptionAdviceTest {

	private static LocalValidatorFactoryBean validator;

	private final ExceptionAdvice advice = new ExceptionAdvice(
		new BoardFileProperties(Path.of("uploads"), DataSize.ofMegabytes(10)), TestMessageSources.accessor());
	private final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/board/v1/posts");

	@BeforeAll
	static void setUpValidator() {
		validator = TestMessageSources.validator();
	}

	@AfterAll
	static void closeValidator() {
		validator.close();
	}

	private static ApiErrorResponse assertError(ResponseEntity<ApiErrorResponse> response, int status, String code) {
		ApiErrorResponse body = response.getBody();
		assertEquals(status, response.getStatusCode().value());
		assertEquals(status, body.getStatus());
		assertEquals(code, body.getCode());
		assertEquals("/api/board/v1/posts", body.getPath());
		assertFalse(body.getMessage().isBlank());
		return body;
	}

	@Test
	void 메서드_파라미터_제약_위반은_400_INVALID_INPUT_과_칸별_오류다() {
		Set<ConstraintViolation<Title>> violations = validator.validate(new Title("toolong"));

		ApiErrorResponse body = assertError(
			advice.handleConstraintViolation(new ConstraintViolationException(violations), request),
			400, "INVALID_INPUT");

		assertEquals(1, body.getErrors().size());
		assertEquals("value", body.getErrors().get(0).field());
	}

	@Test
	void 지원하지_않는_메서드는_405_다() {
		assertError(advice.handleMethodNotSupported(new HttpRequestMethodNotSupportedException("PATCH"), request),
			405, "METHOD_NOT_ALLOWED");
	}

	@Test
	void 지원하지_않는_Content_Type_은_415_다() {
		assertError(advice.handleMediaTypeNotSupported(
			new HttpMediaTypeNotSupportedException(MediaType.TEXT_PLAIN, List.of()), request),
			415, "UNSUPPORTED_MEDIA_TYPE");
	}

	@Test
	void 업로드_크기_초과는_413_이고_한도를_메시지에_넣는다() {
		ApiErrorResponse body = assertError(
			advice.handleMaxUploadSize(new MaxUploadSizeExceededException(10L), request), 413, "FILE_SIZE_EXCEEDED");

		assertTrue(body.getMessage().contains("10MB"), body.getMessage());
	}

	@Test
	void 손상된_multipart_는_400_이다() {
		assertError(advice.handleMultipart(new MultipartException("broken"), request), 400, "INVALID_INPUT");
	}

	@Test
	void 없는_경로는_404_다() {
		assertError(advice.handleNoResource(new NoResourceFoundException(HttpMethod.GET, "/nothing"), request),
			404, "RESOURCE_NOT_FOUND");
	}

	@Test
	void 무결성_제약_위반은_409_DATA_CONFLICT_다() {
		assertError(advice.handleDataIntegrity(
			new DataIntegrityViolationException("fk", new SQLException("FK violation")), request),
			409, "DATA_CONFLICT");
	}

	@Test
	void 처리하지_못한_예외는_500_이고_예외_내용을_응답에_넣지_않는다() {
		ApiErrorResponse body = assertError(
			advice.handleException(new IllegalStateException("secret internal detail"), request),
			500, "INTERNAL_ERROR");

		assertFalse(body.getMessage().contains("secret internal detail"));
		assertNull(body.getErrors());
	}

	/** 제약 위반을 만들기 위한 값 */
	private record Title(@Size(max = 3) String value) {
	}
}
