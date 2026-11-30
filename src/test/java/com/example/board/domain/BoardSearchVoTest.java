package com.example.board.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * BoardSearchVoTest.java
 * @Description
 * <pre>
 *     게시글 목록 기본 정렬 테스트 (작성일 내림차순 = 최신 글 먼저)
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
class BoardSearchVoTest {

	@Test
	void 정렬을_생략하면_작성일_내림차순이다() {
		BoardSearchVo boardSearchVo = new BoardSearchVo();

		assertEquals("createdAt", boardSearchVo.getSort());
		assertEquals("desc", boardSearchVo.getOrder());
	}

	@Test
	void 정렬을_빈_값으로_보내도_기본_정렬을_쓴다() {
		BoardSearchVo boardSearchVo = new BoardSearchVo();
		boardSearchVo.setSort("");
		boardSearchVo.setOrder(" ");

		assertEquals(BoardSearchVo.DEFAULT_SORT, boardSearchVo.getSort());
		assertEquals(BoardSearchVo.DEFAULT_ORDER, boardSearchVo.getOrder());
	}

	@Test
	void 지정한_정렬은_그대로_쓴다() {
		BoardSearchVo boardSearchVo = new BoardSearchVo();
		boardSearchVo.setSort("no");
		boardSearchVo.setOrder("asc");

		assertEquals("no", boardSearchVo.getSort());
		assertEquals("asc", boardSearchVo.getOrder());
	}
}
