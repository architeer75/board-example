package com.example.board.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * ZipcodeKeywordTest.java
 * @Description
 * <pre>
 *     도로명주소 검색어 해석 테스트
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
class ZipcodeKeywordTest {

	private static ZipcodeKeyword parse(String keyword) {
		return ZipcodeKeyword.parse(keyword).orElseThrow();
	}

	@Test
	void 도로명과_건물번호() {
		ZipcodeKeyword keyword = parse("세종대로 209");

		assertEquals(List.of(), keyword.getRegions());
		assertEquals("세종대로", keyword.getName());
		assertFalse(keyword.isMountain());
		assertEquals(209, keyword.getMainNo());
		assertNull(keyword.getSubNo());
	}

	@Test
	void 붙여_쓰거나_공백이_많아도_해석한다() {
		ZipcodeKeyword keyword = parse("  세종대로209  ");

		assertEquals("세종대로", keyword.getName());
		assertEquals(209, keyword.getMainNo());
	}

	@Test
	void 숫자가_들어간_도로명() {
		ZipcodeKeyword keyword = parse("강남대로94길 15");

		assertEquals("강남대로94길", keyword.getName());
		assertEquals(15, keyword.getMainNo());

		ZipcodeKeyword noNumber = parse("테헤란로4길");
		assertEquals("테헤란로4길", noNumber.getName());
		assertNull(noNumber.getMainNo());
	}

	@Test
	void 지번_본번과_부번() {
		ZipcodeKeyword keyword = parse("세종로 77 - 6");

		assertEquals("세종로", keyword.getName());
		assertEquals(77, keyword.getMainNo());
		assertEquals(6, keyword.getSubNo());
	}

	@Test
	void 산_지번은_띄어_쓴_산만_인정한다() {
		ZipcodeKeyword mountain = parse("청운동 산 1-1");
		assertEquals("청운동", mountain.getName());
		assertTrue(mountain.isMountain());
		assertEquals(1, mountain.getMainNo());
		assertEquals(1, mountain.getSubNo());

		assertTrue(parse("청운동 산1-1").isMountain());

		ZipcodeKeyword namsan = parse("남산 1");
		assertEquals("남산", namsan.getName());
		assertFalse(namsan.isMountain());
	}

	@Test
	void 앞_낱말은_지역으로_보고_시도_줄임말을_바꾼다() {
		ZipcodeKeyword keyword = parse("충북 청주시 상당로 155");

		assertEquals(List.of("충청북", "청주시"), keyword.getRegions());
		assertEquals("상당로", keyword.getName());
		assertEquals(155, keyword.getMainNo());
	}

	@Test
	void 형식이_틀리면_해석하지_않는다() {
		for (String keyword : new String[] {null, "", "   ", "209", "로 1", "세종대로 <script>", "a b c d e f 1"}) {
			assertTrue(ZipcodeKeyword.parse(keyword).isEmpty(), String.valueOf(keyword));
		}
	}

	@Test
	void 참고항목은_동_지역의_법정동과_건물명이다() {
		ZipcodeVo seoulZipcodeVo = new ZipcodeVo();
		seoulZipcodeVo.setLegalEmdNm("세종로");
		seoulZipcodeVo.setBuildingName("정부서울청사");
		assertEquals("(세종로, 정부서울청사)", seoulZipcodeVo.getRoadAddrRef());

		ZipcodeVo yangpyeongZipcodeVo = new ZipcodeVo();
		yangpyeongZipcodeVo.setLegalEmdNm("양평읍");
		yangpyeongZipcodeVo.setLegalRiNm("양근리");
		assertNull(yangpyeongZipcodeVo.getRoadAddrRef());
	}
}
