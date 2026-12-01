package com.example.base.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * CryptoUtilsTest.java
 * @Description
 * <pre>
 *     보안 토큰·해시 유틸리티 테스트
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
class CryptoUtilsTest {

	@Test
	void 무작위_토큰은_Base64URL_이고_매번_다르다() {
		String first = CryptoUtils.randomToken(32);
		String second = CryptoUtils.randomToken(32);

		// 32바이트 → Base64 패딩 없이 43자, URL 에 쓸 수 있는 글자만
		assertEquals(43, first.length());
		assertTrue(first.matches("[A-Za-z0-9_-]+"), first);
		assertNotEquals(first, second);
	}

	@Test
	void 무작위_토큰_길이는_1바이트_이상이어야_한다() {
		assertThrows(IllegalArgumentException.class, () -> CryptoUtils.randomToken(0));
	}

	@Test
	void SHA256_해시는_표준_시험값과_같다() {
		// FIPS 180-2 시험 벡터 "abc"
		assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", CryptoUtils.sha256Hex("abc"));
	}

	@Test
	void 고정_시간_비교는_같은_값만_참이다() {
		assertTrue(CryptoUtils.constantTimeEquals("abc", "abc"));
		assertFalse(CryptoUtils.constantTimeEquals("abc", "abd"));
		assertFalse(CryptoUtils.constantTimeEquals("abc", "abcd"));
		assertFalse(CryptoUtils.constantTimeEquals("abc", null));
		assertFalse(CryptoUtils.constantTimeEquals(null, null));
	}
}
