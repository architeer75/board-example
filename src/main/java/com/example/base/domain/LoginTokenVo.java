package com.example.base.domain;

import java.time.LocalDateTime;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * LoginTokenVo.java
 * @Description
 * <pre>
 *     자동 로그인(로그인 상태 유지) 토큰 VO (TB_BOARD_LOGIN_TOKEN)
 *       - 쿠키 값은 "series:토큰" 이고 DB 에는 토큰의 SHA-256 해시만 저장한다.
 *       - 사용자 데이터가 아니라 로그인 수단이므로 공통 컬럼(CREATED_BY/UPDATED_BY)이 없어 BaseVo 를 상속하지 않는다.
 *         (사용자를 삭제하면 ON DELETE CASCADE 로 함께 지워진다)
 * </pre>
 * @Author iwlee
 * @Since 2026.11.28
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.28        iwlee               최초 생성
 * 2026.12.01        iwlee               toString 제외 필드를 필드의 @ToString.Exclude 로 표시
 * </pre>
 */
@Getter
@Setter
@NoArgsConstructor
@ToString
public class LoginTokenVo {

	/** 토큰 시리즈 (쿠키 앞부분, 발급할 때 정하고 바뀌지 않는다) */
	private String series;

	private String userId;

	/** 현재 토큰의 SHA-256 해시 (16진수 64자) */
	@ToString.Exclude
	private String tokenHash;

	/** 직전 토큰의 SHA-256 해시 (바꾼 직후 동시에 온 요청을 위해 잠깐 받는다) */
	@ToString.Exclude
	private String prevTokenHash;

	/** 토큰을 마지막으로 바꾼 일시 */
	private LocalDateTime rotatedAt;

	private LocalDateTime expiresAt;

	private LocalDateTime lastUsedAt;

	private String clientIp;

	private String userAgent;
}
