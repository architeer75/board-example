package com.example.base.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;

import com.example.base.annotation.ExcelColumn;
import com.example.board.domain.BoardPostVo;
import com.fasterxml.jackson.databind.json.JsonMapper;

/**
 * ExcelUtilsTest.java
 * @Description
 * <pre>
 *     엑셀 다운로드 유틸 테스트 (만든 xlsx 를 zip 으로 풀어 내용을 확인한다)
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
class ExcelUtilsTest {

	private static BoardPostVo post(Long rowNo, String title, boolean pinned) {
		BoardPostVo boardPostVo = new BoardPostVo();
		boardPostVo.setRowNo(rowNo);
		boardPostVo.setTitle(title);
		boardPostVo.setWriter("홍길동");
		boardPostVo.setPinned(pinned);
		boardPostVo.setCommentCnt(2);
		boardPostVo.setViewCnt(1234);
		boardPostVo.setContent("본문은 엑셀에 넣지 않는다");
		boardPostVo.setCreatedAt(LocalDateTime.of(2026, 11, 10, 9, 30, 15));
		return boardPostVo;
	}

	/**
	 * xlsx(zip) 안의 파일 이름 → 내용(UTF-8).
	 * FastExcel 은 zip 을 스트리밍으로 쓰므로(데이터 디스크립터) 끝의 중앙 디렉터리를 읽는 ZipFile 로 연다.
	 * (엑셀·ZipFile 은 이 형식을 읽지만, JDK 의 ZipInputStream 은 ZIP64 디스크립터를 거부한다)
	 */
	private static Map<String, String> unzip(byte[] xlsx) throws IOException {
		Path file = Files.createTempFile("excel-utils-test", ".xlsx");
		try {
			Files.write(file, xlsx);
			Map<String, String> entries = new HashMap<>();
			try (ZipFile zip = new ZipFile(file.toFile())) {
				for (ZipEntry entry : Collections.list(zip.entries())) {
					try (InputStream in = zip.getInputStream(entry)) {
						entries.put(entry.getName(),
							decodeCharRefs(new String(in.readAllBytes(), StandardCharsets.UTF_8)));
					}
				}
			}
			return entries;
		} finally {
			Files.deleteIfExists(file);
		}
	}

	/** FastExcel 은 ASCII 밖의 문자를 XML 문자 참조(&#xAC00; 등)로 쓴다. 비교하기 쉽게 문자로 되돌린다. */
	private static String decodeCharRefs(String xml) {
		return Pattern.compile("&#x([0-9a-fA-F]+);").matcher(xml)
			.replaceAll(m -> Matcher.quoteReplacement(Character.toString(Integer.parseInt(m.group(1), 16))));
	}

	@Test
	void ExcelColumn_이_붙은_멤버만_순서대로_열이_된다() {
		List<String> headers = ExcelUtils.columnsOf(BoardPostVo.class).stream().map(ExcelUtils.Column::header).toList();

		assertEquals(List.of("번호", "공지", "제목", "작성자", "작성일", "댓글", "조회"), headers);
	}

	@Test
	void 헤더와_한글_데이터를_UTF8_xlsx_로_쓴다() throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ExcelUtils.write(out, "게시글", BoardPostVo.class,
			List.of(post(null, "[공지] 이용 규칙", true), post(1L, "=SUM(A1) 수식처럼 보이는 제목", false)));

		Map<String, String> xlsx = unzip(out.toByteArray());
		String sheet = xlsx.get("xl/worksheets/sheet1.xml");
		String strings = xlsx.get("xl/sharedStrings.xml");
		String all = sheet + strings;

		assertTrue(xlsx.get("xl/workbook.xml").contains("name=\"게시글\""));
		assertTrue(all.contains("작성일") && all.contains("[공지] 이용 규칙") && all.contains("홍길동"));
		assertTrue(all.contains(">Y<") && all.contains(">N<"), "Boolean 은 Y/N");
		assertFalse(all.contains("본문은 엑셀에 넣지 않는다"), "@ExcelColumn 이 없는 필드는 빠진다");
		assertFalse(sheet.contains("<f>"), "문자열은 수식으로 쓰지 않는다");
		assertTrue(sheet.contains("<pane") && sheet.contains("<autoFilter"), "헤더 틀 고정, 자동 필터");
		assertTrue(xlsx.get("xl/styles.xml").contains("yyyy-mm-dd hh:mm:ss"), "날짜 기본 형식");
		assertTrue(xlsx.get("xl/styles.xml").contains("FFD9E1F2"), "헤더 배경색");
	}

	@Test
	void 다운로드_응답에_xlsx_타입과_UTF8_파일명을_넣는다() throws IOException {
		MockHttpServletResponse response = new MockHttpServletResponse();
		String fileName = ExcelUtils.fileName("게시글_엑셀_다운로드", LocalDate.of(2026, 11, 10));

		ExcelUtils.download(response, fileName, BoardPostVo.class, List.of(post(1L, "제목", false)));

		assertEquals("게시글_엑셀_다운로드_20261110.xlsx", fileName);
		assertTrue(response.getContentType().startsWith(ExcelUtils.CONTENT_TYPE));
		String disposition = response.getHeader("Content-Disposition");
		assertTrue(disposition.startsWith("attachment;"), disposition);
		assertTrue(disposition.contains("filename*=UTF-8''%EA%B2%8C%EC%8B%9C%EA%B8%80_"), disposition);
		assertTrue(unzip(response.getContentAsByteArray()).containsKey("xl/worksheets/sheet1.xml"));
	}

	@Test
	void 시트_이름은_파일명에서_날짜와_확장자를_뺀다() {
		assertEquals("게시글_엑셀_다운로드", ExcelUtils.sheetName("게시글_엑셀_다운로드_20261110.xlsx"));
		assertEquals("a_b_c", ExcelUtils.sheetName("a/b?c.xlsx"));
	}

	@Test
	void ExcelColumn_이_없는_클래스는_다운로드할_수_없다() {
		assertThrows(IllegalArgumentException.class, () -> ExcelUtils.columnsOf(String.class));
	}

	@Test
	void 작성일_getter_재정의는_JSON_형식에_영향이_없다() throws IOException {
		String json = JsonMapper.builder().findAndAddModules().build().writeValueAsString(post(1L, "제목", false));

		assertTrue(json.contains("\"createdAt\":\"2026-11-10 09:30:15\""), json);
	}

	/** 값을 읽을 때 실패하는 VO (다운로드 도중 오류 재현용) */
	static class BrokenVo {

		@ExcelColumn(header = "값")
		public String getValue() {
			throw new IllegalStateException("읽기 실패");
		}
	}

	@Test
	void 응답을_보내기_전에_실패하면_오류_JSON_을_쓸_수_있게_되돌린다() {
		MockHttpServletResponse response = new MockHttpServletResponse();

		assertThrows(IllegalStateException.class,
			() -> ExcelUtils.download(response, "오류.xlsx", BrokenVo.class, List.of(new BrokenVo())));

		assertFalse(response.isCommitted());
		assertEquals("application/json", response.getContentType());
		assertEquals("inline", response.getHeader("Content-Disposition"));
		assertEquals(0, response.getContentAsByteArray().length);
	}
}
