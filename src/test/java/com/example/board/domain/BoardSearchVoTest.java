package com.example.board.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.MutablePropertyValues;
import org.springframework.web.bind.WebDataBinder;

/**
 * BoardSearchVoTest.java
 * @Description
 * <pre>
 *     게시글 검색 조건 테스트
 *       - 기본 정렬 (작성일 내림차순 = 최신 글 먼저)
 *       - 요청 파라미터 바인딩 : 목록 조회는 쿼리 문자열을 WebDataBinder 로 넣는다. (setter 가 있는 속성만 들어간다)
 *         서비스가 채우는 조회자 정보(viewerId, viewerAdmin)는 요청으로 넣을 수 없어야 한다. (대량 할당 방지)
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
 * 2026.12.01        iwlee               조회자 정보(viewerId, viewerAdmin)가 요청 파라미터로 바인딩되지 않는지 검증 추가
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

	@Test
	void 요청_파라미터로_조회자_정보를_넣을_수_없다() {
		BoardSearchVo boardSearchVo = new BoardSearchVo();
		WebDataBinder binder = new WebDataBinder(boardSearchVo, "boardSearchVo");

		binder.bind(new MutablePropertyValues(Map.of(
			"keyword", "공지",
			"page", "2",
			"viewerId", "admin",
			"viewerAdmin", "true")));

		// 검색 조건은 들어가고, 쓸 수 없는(setter 없는) 조회자 정보는 조용히 무시된다. (ignoreUnknownFields 기본값 true)
		assertEquals("공지", boardSearchVo.getKeyword());
		assertEquals(2, boardSearchVo.getPage());
		assertNull(boardSearchVo.getViewerId());
		assertFalse(boardSearchVo.isViewerAdmin());
	}
}
