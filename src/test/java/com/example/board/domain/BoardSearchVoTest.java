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
 * </pre>
 */
class BoardSearchVoTest {

	@Test
	void 정렬을_생략하면_작성일_내림차순이다() {
		BoardSearchVo search = new BoardSearchVo();

		assertEquals("createdAt", search.getSort());
		assertEquals("desc", search.getOrder());
	}

	@Test
	void 정렬을_빈_값으로_보내도_기본_정렬을_쓴다() {
		BoardSearchVo search = new BoardSearchVo();
		search.setSort("");
		search.setOrder(" ");

		assertEquals(BoardSearchVo.DEFAULT_SORT, search.getSort());
		assertEquals(BoardSearchVo.DEFAULT_ORDER, search.getOrder());
	}

	@Test
	void 지정한_정렬은_그대로_쓴다() {
		BoardSearchVo search = new BoardSearchVo();
		search.setSort("no");
		search.setOrder("asc");

		assertEquals("no", search.getSort());
		assertEquals("asc", search.getOrder());
	}
}
