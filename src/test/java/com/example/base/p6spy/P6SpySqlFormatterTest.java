package com.example.base.p6spy;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * P6SpySqlFormatterTest.java
 * @Description
 * <pre>
 *     P6Spy SQL 로그 포맷 단위 테스트
 * </pre>
 * @Author iwlee
 * @Since 2026.11.08
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.08        iwlee               최초 생성
 * </pre>
 */
class P6SpySqlFormatterTest {

	private static final String NL = System.lineSeparator();

	private final P6SpySqlFormatter formatter = new P6SpySqlFormatter();

	@Test
	void Mapper_XML_의_들여쓰기를_유지하고_빈_줄을_지운_뒤_세미콜론으로_끝낸다() {
		// MyBatis 가 만든 SQL: 앞뒤 trim 으로 첫 줄만 들여쓰기 없음 + XML 안쪽 여백(8칸) + <if> 가 빠진 자리의 공백 줄
		String sql = "SELECT P.POST_ID\n             , P.TITLE   \n          FROM TB_BOARD_POST P\n"
			+ "         WHERE 1 = 1\n        \n           AND P.TITLE LIKE CONCAT('%', 'it''s', '%')\n"
			+ "        \n         ORDER BY P.POST_ID DESC\n         LIMIT 10 OFFSET 0";

		String message = formatter.formatMessage(5, "", 3, "statement", "", sql, "");

		assertEquals(String.join(NL,
			"-- 3ms | statement | connection 5",
			"SELECT P.POST_ID",
			"     , P.TITLE",
			"  FROM TB_BOARD_POST P",
			" WHERE 1 = 1",
			"   AND P.TITLE LIKE CONCAT('%', 'it''s', '%')",
			" ORDER BY P.POST_ID DESC",
			" LIMIT 10 OFFSET 0;"), message);
	}

	@Test
	void INSERT_와_UPDATE_도_공통_들여쓰기를_역산한다() {
		String insert = "INSERT INTO TB_BOARD_POST (\n               TITLE\n             , CREATED_BY\n"
			+ "             ) VALUES (\n               '제목'\n             , 2\n             )";
		String update = "UPDATE TB_BOARD_POST\n           SET TITLE = '수정'\n             , UPDATED_AT = NOW()\n"
			+ "         WHERE POST_ID = 1";

		assertEquals(String.join(NL,
			"INSERT INTO TB_BOARD_POST (",
			"       TITLE",
			"     , CREATED_BY",
			"     ) VALUES (",
			"       '제목'",
			"     , 2",
			"     );"), P6SpySqlFormatter.format(insert));
		assertEquals(String.join(NL,
			"UPDATE TB_BOARD_POST",
			"   SET TITLE = '수정'",
			"     , UPDATED_AT = NOW()",
			" WHERE POST_ID = 1;"), P6SpySqlFormatter.format(update));
	}

	@Test
	void SQL_이_없는_commit_은_머리글만_남긴다() {
		assertEquals("-- 0ms | commit | connection 5", formatter.formatMessage(5, "", 0, "commit", "", "", ""));
	}

	@Test
	void 이미_세미콜론으로_끝나면_덧붙이지_않는다() {
		assertEquals("SELECT 1;", P6SpySqlFormatter.format("SELECT 1;"));
	}
}
