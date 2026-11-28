package com.example.board.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.context.support.MessageSourceAccessor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.util.unit.DataSize;

import com.example.base.aop.ExceptionAdvice;
import com.example.base.config.TestMessageSources;
import com.example.base.exception.BusinessException;
import com.example.base.exception.ErrorCode;
import com.example.base.exception.ExcelValidationException;
import com.example.base.progress.ProgressListener;
import com.example.base.properties.BoardFileProperties;
import com.example.base.utils.ExcelUtils;
import com.example.base.utils.ExcelUtils.ExcelRow;
import com.example.base.utils.ExcelUtils.RowError;
import com.example.board.domain.BoardPostExcelVo;
import com.example.board.service.BoardService;
import com.fasterxml.jackson.databind.json.JsonMapper;

/**
 * BoardControllerExcelUploadTest.java
 * @Description
 * <pre>
 *     게시글 엑셀 업로드 API 응답 형식 테스트 (서비스는 mock, DB 불필요)
 *       - 검증 실패 : 400 JSON, errors[] 에 row(엑셀 행 번호) / field(열 이름) / message
 *       - 검증 통과 : 200 application/x-ndjson 진행 상황 줄, 등록 도중 오류는 error 줄
 * </pre>
 * @Author iwlee
 * @Since 2026.11.11
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.11        iwlee               최초 생성
 * 2026.11.26        iwlee               설정 클래스 패키지 변경 (base.config → base.properties)
 * </pre>
 */
class BoardControllerExcelUploadTest {

	private static final String UPLOAD_URL = "/api/board/v1/posts/excel/upload";

	private final BoardService boardService = mock(BoardService.class);
	private final MockMultipartFile file = new MockMultipartFile("file", "게시글.xlsx", ExcelUtils.CONTENT_TYPE,
		new byte[] {1});
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		MessageSourceAccessor messages = TestMessageSources.accessor();
		BoardController controller = new BoardController(boardService, JsonMapper.builder().build(), messages);
		ExceptionAdvice advice = new ExceptionAdvice(
			new BoardFileProperties(Path.of("uploads"), DataSize.ofMegabytes(10)), messages);
		mockMvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(advice).build();
	}

	private static List<ExcelRow<BoardPostExcelVo>> rows(int count) {
		return java.util.stream.IntStream.range(0, count)
			.mapToObj(i -> new ExcelRow<>(i + 2, new BoardPostExcelVo()))
			.toList();
	}

	@Test
	void 값_검증_실패는_400_JSON_으로_행과_열과_메시지를_알린다() throws Exception {
		when(boardService.readPostsExcel(any())).thenThrow(new ExcelValidationException(List.of(
			new RowError(3, "제목", new DefaultMessageSourceResolvable(null, null, "필수 입력 항목입니다.")),
			RowError.of(6, "공지", ExcelUtils.MSG_INVALID_BOOLEAN, "기본 문구"))));

		mockMvc.perform(multipart(UPLOAD_URL).file(file).locale(Locale.KOREAN))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("EXCEL_VALIDATION_FAILED"))
			.andExpect(jsonPath("$.message").value("엑셀 파일에 올바르지 않은 값이 2건 있습니다. 아래 내용을 고친 뒤 다시 업로드해 주세요."))
			.andExpect(jsonPath("$.errors[0].row").value(3))
			.andExpect(jsonPath("$.errors[0].field").value("제목"))
			.andExpect(jsonPath("$.errors[0].message").value("필수 입력 항목입니다."))
			.andExpect(jsonPath("$.errors[1].row").value(6))
			.andExpect(jsonPath("$.errors[1].message").value("Y 또는 N으로 입력해야 합니다."));
	}

	@Test
	void 건수_초과는_400_JSON_으로_알린다() throws Exception {
		when(boardService.readPostsExcel(any()))
			.thenThrow(new BusinessException(ErrorCode.EXCEL_UPLOAD_ROW_LIMIT_EXCEEDED, 100, 101));

		mockMvc.perform(multipart(UPLOAD_URL).file(file).locale(Locale.KOREAN))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("EXCEL_UPLOAD_ROW_LIMIT_EXCEEDED"))
			.andExpect(jsonPath("$.message").value("한 번에 최대 100개까지 일괄 등록할 수 있습니다. (현재 101개) 파일을 나누어 업로드해 주세요."));
	}

	@Test
	void 검증을_통과하면_NDJSON_으로_진행_상황과_완료를_보낸다() throws Exception {
		List<ExcelRow<BoardPostExcelVo>> rows = rows(3);
		when(boardService.readPostsExcel(any())).thenReturn(rows);
		when(boardService.createPostsFromExcel(any(), any())).thenAnswer(invocation -> {
			ProgressListener listener = invocation.getArgument(1);
			listener.onProgress(0, 3);
			listener.onProgress(2, 3);
			listener.onProgress(3, 3);
			return 3;
		});

		String body = mockMvc.perform(multipart(UPLOAD_URL).file(file))
			.andExpect(status().isOk())
			.andExpect(header().string("Content-Type", "application/x-ndjson;charset=UTF-8"))
			.andReturn().getResponse().getContentAsString();

		assertEquals(List.of(
			"{\"type\":\"progress\",\"processed\":0,\"total\":3,\"percent\":0}",
			"{\"type\":\"progress\",\"processed\":2,\"total\":3,\"percent\":66}",
			"{\"type\":\"progress\",\"processed\":3,\"total\":3,\"percent\":100}",
			"{\"type\":\"done\",\"processed\":3,\"total\":3,\"percent\":100}"), List.of(body.split("\n")));
	}

	@Test
	void 진행_상황을_보낸_뒤의_오류는_error_줄로_보낸다() throws Exception {
		when(boardService.readPostsExcel(any())).thenReturn(rows(2));
		when(boardService.createPostsFromExcel(any(), any())).thenAnswer(invocation -> {
			((ProgressListener)invocation.getArgument(1)).onProgress(0, 2);
			throw new IllegalStateException("DB 오류 재현");
		});

		String body = mockMvc.perform(multipart(UPLOAD_URL).file(file).locale(Locale.KOREAN))
			.andExpect(status().isOk())
			.andReturn().getResponse().getContentAsString();

		assertEquals("{\"type\":\"error\",\"code\":\"INTERNAL_ERROR\",\"message\":\"서버 처리 중 오류가 발생했습니다.\"}",
			body.split("\n")[1]);
	}

	@Test
	void 등록_전_오류는_JSON_오류로_응답한다() throws Exception {
		when(boardService.readPostsExcel(any())).thenReturn(rows(1));
		when(boardService.createPostsFromExcel(any(), any())).thenThrow(new ExcelValidationException(List.of(
			RowError.of(2, "공지", "excel.pinned.limit", "기본 문구", 5, 5))));

		mockMvc.perform(multipart(UPLOAD_URL).file(file).locale(Locale.KOREAN))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith("application/json"))
			.andExpect(jsonPath("$.errors[0].message")
				.value("붙박이글은 최대 5개까지 등록할 수 있습니다. (이미 5개 등록됨) 공지를 N으로 바꿔 주세요."));
	}

	@Test
	void 관리자가_아니면_양식도_내려받을_수_없다() throws Exception {
		doThrow(new BusinessException(ErrorCode.ADMIN_ONLY)).when(boardService).checkExcelUploadPermission();

		mockMvc.perform(get("/api/board/v1/posts/excel/template").locale(Locale.KOREAN))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("ADMIN_ONLY"));
	}

	@Test
	void 관리자는_업로드_양식을_내려받는다() throws Exception {
		mockMvc.perform(get("/api/board/v1/posts/excel/template"))
			.andExpect(status().isOk())
			.andExpect(header().string("Content-Type", ExcelUtils.CONTENT_TYPE))
			.andExpect(header().string("Content-Disposition",
				org.hamcrest.Matchers.containsString("filename*=UTF-8''%EA%B2%8C%EC%8B%9C%EA%B8%80")));
	}
}
