package com.example.base.utils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * CryptoUtils.java
 * @Description
 * <pre>
 *     보안 토큰·해시 유틸리티
 *       - randomToken : 추측할 수 없는 무작위 토큰 (SecureRandom, URL·쿠키에 그대로 쓰는 Base64URL)
 *       - sha256Hex : 토큰을 DB 에 저장할 때 쓰는 SHA-256 해시 (원문 대신 해시만 저장한다)
 *       - constantTimeEquals : 해시·토큰 비교 (비교 시간으로 값을 한 글자씩 추측하는 타이밍 공격 방지)
 *     자동 로그인 토큰(LoginTokenServiceImpl)에서 쓰며, 비밀번호 재설정·이메일 인증 같은 토큰 기능에도 그대로 쓴다.
 *     사용자 비밀번호는 여기서 다루지 않는다. (느린 해시인 bcrypt, SecurityConfig.passwordEncoder)
 * </pre>
 * @Author iwlee
 * @Since 2026.12.01
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.12.01        iwlee               최초 생성 (LoginTokenServiceImpl 에서 분리)
 * </pre>
 */
public final class CryptoUtils {

	/** 스레드 안전하며 만들 때 비용이 크므로 하나를 같이 쓴다. */
	private static final SecureRandom RANDOM = new SecureRandom();

	private CryptoUtils() {
	}

	/**
	 * 무작위 토큰을 만든다. (Base64URL, 패딩 없음. 32바이트면 43자)
	 * @param byteLength 무작위 바이트 수 (보안 토큰은 32 이상을 권한다)
	 * @return URL·쿠키에 그대로 쓸 수 있는 토큰
	 */
	public static String randomToken(int byteLength) {
		if (byteLength <= 0) {
			throw new IllegalArgumentException("byteLength 는 1 이상이어야 한다: " + byteLength);
		}
		byte[] bytes = new byte[byteLength];
		RANDOM.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	/**
	 * 문자열(UTF-8)의 SHA-256 해시를 16진수 소문자 64자로 만든다.
	 * 무작위 토큰처럼 원문이 충분히 긴 값에 쓴다. 짧은 값(비밀번호 등)은 사전 공격에 약하므로 쓰지 않는다.
	 * @param value 해시할 값
	 * @return SHA-256 해시 (16진수 64자)
	 */
	public static String sha256Hex(String value) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException e) {
			// 모든 Java 구현은 SHA-256 을 제공해야 하므로(Java SE 명세) 실제로는 일어나지 않는다.
			throw new IllegalStateException("SHA-256 을 쓸 수 없다.", e);
		}
	}

	/**
	 * 두 문자열을 고정 시간으로 비교한다. (내용과 관계없이 같은 시간이 걸린다. 길이가 다르면 바로 false)
	 * {@code String.equals} 는 처음 다른 글자에서 멈추므로 응답 시간으로 값을 추측할 수 있다.
	 * @param left 비교할 값 (null 이면 false)
	 * @param right 비교할 값 (null 이면 false)
	 * @return 둘 다 null 이 아니고 같으면 true
	 */
	public static boolean constantTimeEquals(String left, String right) {
		if (left == null || right == null) {
			return false;
		}
		return MessageDigest.isEqual(left.getBytes(StandardCharsets.UTF_8), right.getBytes(StandardCharsets.UTF_8));
	}
}
