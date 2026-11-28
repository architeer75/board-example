package com.example.base.p6spy;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import com.p6spy.engine.spy.appender.MessageFormattingStrategy;

/**
 * P6SpySqlFormatter.java
 * @Description
 * <pre>
 *     P6Spy SQL 로그 포맷 (spy.properties 의 logMessageFormat)
 *       - 파라미터가 바인딩된 SQL 을 Mapper XML 의 줄바꿈/들여쓰기(SQL 코딩 표준) 그대로 출력하고 끝에 ';' 를 붙인다.
 *         → 로그에서 SQL 부분을 복사해 SQL 도구에 바로 붙여 넣어 실행할 수 있다.
 *       - 첫 줄은 SQL 주석(--)으로 실행 시간 / 분류 / 커넥션 ID 를 남긴다.
 *       - 빈 줄(동적 SQL 의 &lt;if&gt; 가 빠진 자리)과 줄 끝 공백은 지우고, 공통 들여쓰기(XML 태그 안쪽 여백)는 걷어낸다.
 *
 *     예)
 *       -- 3ms | statement | connection 5
 *       SELECT P.POST_ID
 *         FROM TB_BOARD_POST P
 *        WHERE P.POST_ID = 1;
 * </pre>
 * @Author iwlee
 * @Since 2026.11.08
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.08        iwlee               최초 생성
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * </pre>
 */
public class P6SpySqlFormatter implements MessageFormattingStrategy {

	private static final String NEW_LINE = System.lineSeparator();

	@Override
	public String formatMessage(int connectionId, String now, long elapsed, String category,
		String prepared, String sql, String url) {
		String header = "-- " + elapsed + "ms | " + category + " | connection " + connectionId;
		if (sql == null || sql.isBlank()) {
			return header; // commit, rollback 등
		}
		return header + NEW_LINE + format(sql);
	}

	/** 빈 줄과 줄 끝 공백을 지우고 공통 들여쓰기를 걷어낸 뒤 ';' 로 끝낸다. */
	static String format(String sql) {
		List<String> lines = Arrays.stream(sql.split("\\R"))
			.map(P6SpySqlFormatter::stripTrailing)
			.filter(line -> !line.isEmpty())
			.toList();
		if (lines.isEmpty()) {
			return sql;
		}

		/*
		 * MyBatis 는 SQL 앞뒤 공백을 trim 하므로 첫 줄(SELECT/INSERT/UPDATE/DELETE)만 들여쓰기가 없다.
		 * 첫 줄의 원래 들여쓰기(= 공통 들여쓰기)는 나머지 줄과 SQL 코딩 표준으로 계산한다.
		 */
		List<String> rest = lines.subList(1, lines.size());
		int base = baseIndent(rest);
		StringBuilder body = new StringBuilder(lines.get(0).strip());
		for (String line : rest) {
			body.append(NEW_LINE).append(line.substring(Math.min(base, leadingSpaces(line))));
		}
		return body.toString().endsWith(";") ? body.toString() : body + ";";
	}

	/**
	 * SQL 코딩 표준(river 스타일)에서 각 키워드는 문장 첫 키워드(SELECT 등 6자)의 끝에 오른쪽 정렬된다.
	 * 예) "  FROM" = 공통 들여쓰기 + 2, " WHERE" = + 1, "   AND" = + 3, "     ," = + 5
	 * 들여쓰기가 가장 작은 줄의 키워드로 공통 들여쓰기를 역산한다.
	 */
	private static int baseIndent(List<String> rest) {
		String shallowest = null;
		for (String line : rest) {
			if (shallowest == null || leadingSpaces(line) < leadingSpaces(shallowest)) {
				shallowest = line;
			}
		}
		if (shallowest == null) {
			return 0;
		}
		int offset = RIVER_OFFSETS.getOrDefault(firstWord(shallowest.strip()), 0);
		return Math.max(0, leadingSpaces(shallowest) - offset);
	}

	private static final Map<String, Integer> RIVER_OFFSETS = Map.ofEntries(
		Map.entry("FROM", 2),
		Map.entry("WHERE", 1), Map.entry("ORDER", 1), Map.entry("GROUP", 1), Map.entry("LIMIT", 1),
		Map.entry("INNER", 1), Map.entry("LEFT", 2), Map.entry("RIGHT", 1), Map.entry("CROSS", 1),
		Map.entry("UNION", 1),
		Map.entry("SET", 3), Map.entry("AND", 3),
		Map.entry("OR", 4), Map.entry("ON", 4),
		Map.entry(",", 5), Map.entry(")", 5));

	private static String firstWord(String line) {
		if (line.startsWith(",") || line.startsWith(")")) {
			return line.substring(0, 1);
		}
		int end = 0;
		while (end < line.length() && Character.isLetter(line.charAt(end))) {
			end++;
		}
		return line.substring(0, end).toUpperCase();
	}

	private static String stripTrailing(String line) {
		return line.replace('\t', ' ').stripTrailing();
	}

	private static int leadingSpaces(String line) {
		int count = 0;
		while (count < line.length() && line.charAt(count) == ' ') {
			count++;
		}
		return count;
	}
}
