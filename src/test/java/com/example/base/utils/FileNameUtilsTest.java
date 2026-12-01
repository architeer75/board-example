package com.example.base.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/**
 * FileNameUtilsTest.java
 * @Description
 * <pre>
 *     업로드 파일 이름 유틸리티 테스트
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
class FileNameUtilsTest {

	@Test
	void 경로를_떼고_파일_이름만_남긴다() {
		assertEquals("보고서.pdf", FileNameUtils.safeName("C:\\Users\\me\\보고서.pdf", 255));
		assertEquals("a.txt", FileNameUtils.safeName("../../etc/a.txt", 255));
		assertEquals("a.txt", FileNameUtils.safeName("  a.txt  ", 255));
	}

	@Test
	void 빈_이름은_unnamed_로_바꾸고_긴_이름은_자른다() {
		assertEquals(FileNameUtils.UNNAMED, FileNameUtils.safeName(null, 255));
		assertEquals(FileNameUtils.UNNAMED, FileNameUtils.safeName("dir/", 255));
		assertEquals("abcde", FileNameUtils.safeName("abcdefgh.txt", 5));
	}

	@Test
	void 안전한_확장자만_꺼낸다() {
		assertEquals("pdf", FileNameUtils.extension("a.b.pdf"));
		assertEquals("PDF", FileNameUtils.extension("a.PDF"));
		assertNull(FileNameUtils.extension("noext"));
		assertNull(FileNameUtils.extension(".bashrc"));
		assertNull(FileNameUtils.extension("a."));
		assertNull(FileNameUtils.extension("a.p df"));
		assertNull(FileNameUtils.extension("a.thisextensioniswaytoolong"));
		assertNull(FileNameUtils.extension(null));
	}
}
