package com.example.board.domain;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import lombok.Getter;
import lombok.ToString;

/**
 * ZipcodeKeyword.java
 * @Description
 * <pre>
 *     도로명주소 검색어 해석 결과 (ZipcodeMapper.xml 검색 조건)
 *       - 검색어 끝의 번호를 떼어 내고, 남은 마지막 낱말을 이름(도로명 또는 동·리), 그 앞 낱말을 지역(시도·시군구·읍면동)으로 본다.
 *           "종로구 세종대로 209"  → 지역 [종로구], 이름 세종대로, 번호 209
 *           "세종대로209"          → 이름 세종대로, 번호 209 (붙여 써도 된다)
 *           "강남대로94길 15"      → 이름 강남대로94길, 번호 15
 *           "세종로 77-6"          → 이름 세종로, 번호 77-6
 *           "청운동 산 1-1"        → 이름 청운동, 산, 번호 1-1 (산은 앞에 띄어 써야 한다. '남산 1' 은 이름 남산)
 *           "세종대로"             → 이름 세종대로, 번호 없음 (그 도로의 모든 건물)
 *       - 같은 이름이 도로명이기도 하고 법정동이기도 하므로(예: 세종로) 도로명과 지번을 함께 찾는다. (산은 지번만)
 *       - 자주 쓰는 시도 줄임말(충북, 경남 등)은 정식 이름의 앞부분으로 바꾼다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.12
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.12        iwlee               최초 생성
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * </pre>
 */
@Getter
@ToString
public final class ZipcodeKeyword {

	/** 이름 최소 글자 수 (한 글자는 결과가 너무 많다) */
	public static final int MIN_NAME_LENGTH = 2;
	/** 지역 낱말 최대 개수 (시도 시군구 구 읍면동) */
	public static final int MAX_REGIONS = 4;

	private static final Pattern ALLOWED = Pattern.compile("^[0-9A-Za-z가-힣.·\\- ]+$");
	private static final Pattern NUMBER_TAIL = Pattern.compile(
		"^(.*?)(\\s+산\\s*|\\s*)(\\d{1,5})(?:\\s*-\\s*(\\d{1,5}))?$");
	private static final Map<String, String> SIDO_ALIASES = Map.of(
		"충북", "충청북", "충남", "충청남", "경북", "경상북", "경남", "경상남");

	private final List<String> regions;
	private final String name;
	private final boolean mountain;
	private final Integer mainNo;
	private final Integer subNo;

	private ZipcodeKeyword(List<String> regions, String name, boolean mountain, Integer mainNo, Integer subNo) {
		this.regions = regions;
		this.name = name;
		this.mountain = mountain;
		this.mainNo = mainNo;
		this.subNo = subNo;
	}

	/**
	 * 주소 검색어를 지역·도로명(동·리)·번호로 해석한다.
	 * @param keyword 검색어 (예: 세종대로 209, 청운동 산 1-1)
	 * @return 해석한 검색어, 형식에 맞지 않으면 empty
	 */
	public static Optional<ZipcodeKeyword> parse(String keyword) {
		if (keyword == null) {
			return Optional.empty();
		}
		String text = keyword.trim().replaceAll("\\s+", " ");
		if (text.isEmpty() || !ALLOWED.matcher(text).matches()) {
			return Optional.empty();
		}

		String namePart = text;
		boolean mountain = false;
		Integer mainNo = null;
		Integer subNo = null;
		Matcher matcher = NUMBER_TAIL.matcher(text);
		if (matcher.matches()) {
			namePart = matcher.group(1).trim();
			mountain = matcher.group(2).contains("산");
			mainNo = Integer.valueOf(matcher.group(3));
			subNo = matcher.group(4) == null ? null : Integer.valueOf(matcher.group(4));
		}

		List<String> words = new ArrayList<>(Arrays.asList(namePart.split(" ")));
		String name = words.remove(words.size() - 1);
		if (name.length() < MIN_NAME_LENGTH || words.size() > MAX_REGIONS) {
			return Optional.empty();
		}
		List<String> regions = words.stream().map(word -> SIDO_ALIASES.getOrDefault(word, word)).toList();
		return Optional.of(new ZipcodeKeyword(regions, name, mountain, mainNo, subNo));
	}
}
