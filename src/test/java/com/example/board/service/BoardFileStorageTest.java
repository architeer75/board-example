package com.example.board.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;

import com.example.base.exception.BusinessException;
import com.example.base.exception.ErrorCode;
import com.example.base.properties.BoardFileProperties;
import com.example.board.domain.BoardFileVo;

/**
 * BoardFileStorageTest.java
 * @Description
 * <pre>
 *     첨부 파일 저장 규칙 단위 테스트 (임시 폴더 사용, DB 불필요)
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
class BoardFileStorageTest {

	/** 2026-11-07 10:20:05 (Asia/Seoul) */
	private static final long EPOCH = 1794014405L;

	@TempDir
	Path root;

	private BoardFileStorage storage;

	@BeforeEach
	void setUp() {
		Clock clock = Clock.fixed(Instant.ofEpochSecond(EPOCH), ZoneId.of("Asia/Seoul"));
		storage = new BoardFileStorage(new BoardFileProperties(root, DataSize.ofMegabytes(10)), clock);
	}

	@Test
	void 날짜_폴더에_epoch_초_파일명으로_확장자를_유지해_저장한다() throws Exception {
		byte[] content = "안녕하세요".getBytes(StandardCharsets.UTF_8);

		BoardFileVo boardFileVo = storage.store(new MockMultipartFile("files", "가나다.txt", "text/plain", content));

		assertEquals("가나다.txt", boardFileVo.getOriginFileName());
		assertEquals(EPOCH + ".txt", boardFileVo.getStoredFileName());
		assertEquals("txt", boardFileVo.getFileExt());
		assertEquals("2026/11/07", boardFileVo.getFilePath());
		assertEquals(content.length, boardFileVo.getFileSize());
		Path saved = root.resolve("2026").resolve("11").resolve("07").resolve(EPOCH + ".txt");
		assertTrue(Files.isRegularFile(saved));
		assertEquals("안녕하세요", Files.readString(saved, StandardCharsets.UTF_8));
	}

	@Test
	void 같은_초에_올라온_파일은_순번을_붙여_덮어쓰지_않는다() {
		BoardFileVo firstBoardFileVo = storage.store(new MockMultipartFile("files", "a.PDF", null, new byte[1]));
		BoardFileVo secondBoardFileVo = storage.store(new MockMultipartFile("files", "b.PDF", null, new byte[2]));

		assertEquals(EPOCH + ".PDF", firstBoardFileVo.getStoredFileName());
		assertEquals(EPOCH + "_1.PDF", secondBoardFileVo.getStoredFileName());
	}

	@Test
	void 확장자가_없거나_경로가_포함된_원본명도_안전하게_저장한다() {
		BoardFileVo noExtBoardFileVo = storage.store(new MockMultipartFile("files", "README", null, new byte[1]));
		BoardFileVo withPathBoardFileVo = storage
			.store(new MockMultipartFile("files", "C:\\Users\\me\\보고서.final.docx", null, new byte[1]));

		assertEquals(String.valueOf(EPOCH), noExtBoardFileVo.getStoredFileName());
		assertNull(noExtBoardFileVo.getFileExt());
		assertEquals("보고서.final.docx", withPathBoardFileVo.getOriginFileName());
		assertEquals(EPOCH + ".docx", withPathBoardFileVo.getStoredFileName());
	}

	@Test
	void 트랜잭션_밖에서_삭제를_요청하면_바로_지우고_없는_파일은_다운로드할_수_없다() {
		BoardFileVo boardFileVo = storage.store(new MockMultipartFile("files", "x.txt", null, new byte[1]));

		storage.deleteAfterCommit(List.of(boardFileVo));

		assertFalse(Files.exists(root.resolve(boardFileVo.getFilePath()).resolve(boardFileVo.getStoredFileName())));
		BusinessException ex = assertThrows(BusinessException.class, () -> storage.load(boardFileVo));
		assertEquals(ErrorCode.FILE_NOT_FOUND, ex.getErrorCode());
	}

	@Test
	void 업로드_루트를_벗어나는_경로는_거부한다() {
		BoardFileVo boardFileVo = new BoardFileVo();
		boardFileVo.setFilePath("../..");
		boardFileVo.setStoredFileName("secret.txt");

		BusinessException ex = assertThrows(BusinessException.class, () -> storage.load(boardFileVo));
		assertEquals(ErrorCode.FILE_NOT_FOUND, ex.getErrorCode());
	}
}
