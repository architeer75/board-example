package com.example.base.utils;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.MessageSourceAccessor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import com.example.base.annotation.ExcelColumn;
import com.example.base.config.TestMessageSources;
import com.example.base.exception.BusinessException;
import com.example.base.exception.ErrorCode;
import com.example.base.exception.ExcelValidationException;
import com.example.base.utils.ExcelUtils.ExcelRow;
import com.example.board.domain.BoardPostExcelVo;

/**
 * ExcelUtilsReadTest.java
 * @Description
 * <pre>
 *     ExcelUtils 엑셀 업로드(read) 검증 테스트
 *       - 테스트 파일 : src/test/resources/excel/upload (직접 업로드해 볼 수 있는 샘플이기도 하다. 같은 폴더 README.md)
 *       - 메시지는 실제 메시지소스(messages.properties, 한국어)로 확인한다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.28
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.28        iwlee               최초 생성
 * 2026.11.30        iwlee               XxxVo 타입 지역 변수 이름을 xxxVo 로 통일
 * </pre>
 */
class ExcelUtilsReadTest {

	private static final int MAX_ROWS = 100;
	private static final String DIR = "/excel/upload/";

	private static LocalValidatorFactoryBean validator;
	private static MessageSourceAccessor messages;

	@BeforeAll
	static void setUpValidator() {
		messages = TestMessageSources.accessor();
		validator = TestMessageSources.validator();
	}

	@AfterAll
	static void tearDownValidator() {
		validator.close();
	}

	@BeforeEach
	void korean() {
		LocaleContextHolder.setLocale(Locale.KOREAN);
	}

	@AfterEach
	void resetLocale() {
		LocaleContextHolder.resetLocaleContext();
	}

	private static MockMultipartFile upload(String name) throws IOException {
		try (InputStream in = ExcelUtilsReadTest.class.getResourceAsStream(DIR + name)) {
			assertTrue(in != null, "테스트 파일 없음: " + name);
			return new MockMultipartFile("file", name, ExcelUtils.CONTENT_TYPE, in.readAllBytes());
		}
	}

	private static List<ExcelRow<BoardPostExcelVo>> read(String name) throws IOException {
		return ExcelUtils.read(upload(name), BoardPostExcelVo.class, MAX_ROWS, validator);
	}

	private static BusinessException readFails(String name) {
		return assertThrows(BusinessException.class, () -> read(name));
	}

	/** 오류 한 건을 "행|열|메시지" 로 */
	private static String text(ExcelUtils.RowError error) {
		return error.row() + "|" + error.column() + "|" + messages.getMessage(error.message(), Locale.KOREAN);
	}

	@Test
	void 정상_파일은_엑셀_행_번호와_함께_모든_행을_읽는다() throws IOException {
		List<ExcelRow<BoardPostExcelVo>> rows = read("01_정상_10건.xlsx");

		assertEquals(10, rows.size());
		assertEquals(2, rows.get(0).rowNum(), "헤더가 1행이므로 데이터는 2행부터");
		assertEquals(11, rows.get(9).rowNum());
		BoardPostExcelVo boardPostExcelVo = rows.get(0).data();
		assertEquals("[엑셀 업로드] 엑셀 업로드 기능이 추가되었습니다", boardPostExcelVo.getTitle());
		assertTrue(boardPostExcelVo.getContent().contains("\n"), "셀 안 줄바꿈 유지");
		assertEquals(Boolean.FALSE, boardPostExcelVo.getPinned());
		assertNull(rows.get(1).data().getPinned(), "빈 공지는 null (등록 시 일반 글)");
		assertEquals(Boolean.FALSE, rows.get(4).data().getPinned(), "소문자 n 도 N");
		assertEquals("[엑셀 업로드] =SUM(1,2) 수식처럼 보이는 제목", rows.get(9).data().getTitle());
	}

	@Test
	void 최대_건수까지는_등록할_수_있다() throws IOException {
		assertEquals(MAX_ROWS, read("02_정상_최대_100건.xlsx").size());
	}

	@Test
	void 최대_건수를_넘으면_건수_오류로_알린다() {
		BusinessException ex = readFails("03_오류_101건_초과.xlsx");

		assertEquals(ErrorCode.EXCEL_UPLOAD_ROW_LIMIT_EXCEEDED, ex.getErrorCode());
		assertArrayEquals(new Object[] {MAX_ROWS, 101}, ex.getMessageArgs());
	}

	@Test
	void 값_오류는_모든_행의_오류를_행과_열_순서로_모아서_알린다() {
		ExcelValidationException ex = assertThrows(ExcelValidationException.class, () -> read("04_오류_값_검증.xlsx"));

		assertEquals(ErrorCode.EXCEL_VALIDATION_FAILED, ex.getErrorCode());
		assertEquals(List.of(
			"3|제목|필수 입력 항목입니다.",
			"4|제목|200자 이하로 입력해야 합니다.",
			"5|내용|필수 입력 항목입니다.",
			"6|공지|Y 또는 N으로 입력해야 합니다.",
			"7|내용|10000자 이하로 입력해야 합니다.",
			"10|제목|필수 입력 항목입니다.",
			"10|내용|필수 입력 항목입니다.",
			"10|공지|Y 또는 N으로 입력해야 합니다."), ex.getErrors().stream().map(ExcelUtilsReadTest::text).toList());
		assertArrayEquals(new Object[] {8}, ex.getMessageArgs());
	}

	@Test
	void 데이터가_없으면_알린다() {
		assertEquals(ErrorCode.EXCEL_NO_DATA, readFails("05_오류_데이터_없음.xlsx").getErrorCode());
	}

	@Test
	void 양식의_열이_없으면_없는_열_이름을_알린다() {
		BusinessException ex = readFails("06_오류_양식_불일치.xlsx");

		assertEquals(ErrorCode.EXCEL_INVALID_HEADER, ex.getErrorCode());
		assertArrayEquals(new Object[] {"내용, 공지"}, ex.getMessageArgs());
	}

	@Test
	void xlsx_로_읽을_수_없는_파일은_거부한다() {
		assertEquals(ErrorCode.EXCEL_INVALID_FILE, readFails("07_오류_손상된_파일.xlsx").getErrorCode());
	}

	@Test
	void 확장자가_xlsx_가_아니면_거부한다() {
		assertEquals(ErrorCode.EXCEL_INVALID_FILE, readFails("08_오류_확장자_csv.csv").getErrorCode());
		assertEquals(ErrorCode.EXCEL_INVALID_FILE, assertThrows(BusinessException.class,
			() -> ExcelUtils.read(new MockMultipartFile("file", "a.xlsx", null, new byte[0]),
				BoardPostExcelVo.class, MAX_ROWS, validator))
			.getErrorCode(), "빈 파일");
		assertTrue(ExcelUtils.isXlsxFileName("A.XLSX"));
	}

	@Test
	void 열_순서가_달라도_헤더_이름으로_찾고_모르는_열은_무시한다() throws IOException {
		List<ExcelRow<BoardPostExcelVo>> rows = read("11_정상_열순서_변경_3건.xlsx");

		assertEquals(3, rows.size());
		assertEquals("[엑셀 업로드] 열 순서 변경 1", rows.get(0).data().getTitle());
		assertEquals("열 순서가 달라도 헤더 이름으로 찾습니다.", rows.get(0).data().getContent());
		assertEquals(Boolean.FALSE, rows.get(0).data().getPinned());
	}

	@Test
	void 붙박이글_Y_는_true_로_읽는다() throws IOException {
		assertEquals(Boolean.TRUE, read("10_정상_붙박이글_1건.xlsx").get(0).data().getPinned());
	}

	@Test
	void 내려받은_양식은_헤더_검증을_통과하고_입력_안내_메모가_있다() throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ExcelUtils.write(out, "게시글_엑셀_업로드_양식", BoardPostExcelVo.class, List.of());

		BusinessException ex = assertThrows(BusinessException.class, () -> ExcelUtils.read(
			new ByteArrayInputStream(out.toByteArray()), BoardPostExcelVo.class, MAX_ROWS, validator));
		assertEquals(ErrorCode.EXCEL_NO_DATA, ex.getErrorCode(), "양식 그대로면 헤더는 맞고 데이터만 없다");

		String comments = zipEntryStartingWith(out.toByteArray(), "xl/comments");
		assertTrue(comments.contains("200") && comments.contains("Alt + Enter"), comments);
	}

	@Test
	void 다운로드_형식으로_쓴_파일을_그대로_다시_읽을_수_있다() throws IOException {
		BoardPostExcelVo boardPostExcelVo = new BoardPostExcelVo();
		boardPostExcelVo.setTitle("왕복 테스트");
		boardPostExcelVo.setContent("첫 줄\n둘째 줄");
		boardPostExcelVo.setPinned(true);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ExcelUtils.write(out, "sheet", BoardPostExcelVo.class, List.of(boardPostExcelVo));

		BoardPostExcelVo readBoardPostExcelVo = ExcelUtils.read(new ByteArrayInputStream(out.toByteArray()),
			BoardPostExcelVo.class, MAX_ROWS, validator).get(0).data();

		assertEquals("왕복 테스트", readBoardPostExcelVo.getTitle());
		assertEquals("첫 줄\n둘째 줄", readBoardPostExcelVo.getContent());
		assertEquals(Boolean.TRUE, readBoardPostExcelVo.getPinned(), "Boolean 은 Y 로 쓰고 Y 를 true 로 읽는다");
	}

	/** 숫자·날짜 변환 확인용 : 같은 헤더를 문자열로 쓰는 VO 와 타입으로 읽는 VO */
	static class TextVo {

		@ExcelColumn(header = "수량", order = 1)
		Object count;
		@ExcelColumn(header = "금액", order = 2)
		Object amount;
		@ExcelColumn(header = "일자", order = 3)
		Object day;
	}

	static class TypedVo {

		@ExcelColumn(header = "수량", order = 1)
		Integer count;
		@ExcelColumn(header = "금액", order = 2)
		BigDecimal amount;
		@ExcelColumn(header = "일자", order = 3)
		LocalDate day;
	}

	private static TextVo textRow(Object count, Object amount, Object day) {
		TextVo textVo = new TextVo();
		textVo.count = count;
		textVo.amount = amount;
		textVo.day = day;
		return textVo;
	}

	private static byte[] xlsx(TextVo... rows) throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ExcelUtils.write(out, "sheet", TextVo.class, List.of(rows));
		return out.toByteArray();
	}

	@Test
	void 숫자와_날짜는_셀_타입과_문자열_모두_읽고_잘못된_값은_행별로_알린다() throws IOException {
		TextVo cellsTextVo = textRow(3, new BigDecimal("1234.5"), LocalDate.of(2026, 11, 11)); // 숫자·날짜 셀
		TextVo textsTextVo = textRow("1,000", "12.30", "2026-11-12"); // 문자열
		TextVo wrongTextVo = textRow("1.5", "abc", "2026/13/45"); // 오류 3건

		byte[] invalid = xlsx(cellsTextVo, textsTextVo, wrongTextVo);
		ExcelValidationException ex = assertThrows(ExcelValidationException.class,
			() -> ExcelUtils.read(new ByteArrayInputStream(invalid), TypedVo.class, MAX_ROWS, validator));
		assertEquals(List.of("4|수량|정수로 입력해야 합니다.", "4|금액|숫자로 입력해야 합니다.", "4|일자|날짜(yyyy-mm-dd)로 입력해야 합니다."),
			ex.getErrors().stream().map(ExcelUtilsReadTest::text).toList());

		List<ExcelRow<TypedVo>> rows = ExcelUtils.read(new ByteArrayInputStream(xlsx(cellsTextVo, textsTextVo)),
			TypedVo.class, MAX_ROWS, validator);
		assertEquals(3, rows.get(0).data().count);
		assertEquals(0, new BigDecimal("1234.5").compareTo(rows.get(0).data().amount));
		assertEquals(LocalDate.of(2026, 11, 11), rows.get(0).data().day);
		assertEquals(1000, rows.get(1).data().count);
		assertEquals(0, new BigDecimal("12.30").compareTo(rows.get(1).data().amount));
		assertEquals(LocalDate.of(2026, 11, 12), rows.get(1).data().day);
	}

	private static String zipEntryStartingWith(byte[] xlsx, String prefix) throws IOException {
		Path file = Files.createTempFile("excel-read-test", ".xlsx");
		try {
			Files.write(file, xlsx);
			try (ZipFile zip = new ZipFile(file.toFile())) {
				for (ZipEntry entry : Collections.list(zip.entries())) {
					if (entry.getName().startsWith(prefix)) {
						try (InputStream in = zip.getInputStream(entry)) {
							return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
						}
					}
				}
			}
			return "";
		} finally {
			Files.deleteIfExists(file);
		}
	}
}
