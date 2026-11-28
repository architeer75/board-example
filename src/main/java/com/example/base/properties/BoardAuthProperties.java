package com.example.base.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * BoardAuthProperties.java
 * @Description
 * <pre>
 *     로그인 설정 (application.yml board.auth.*)
 *       - max-login-fail : 연속 로그인 실패(비밀번호 불일치) 몇 번에 계정을 잠글지 (기본 5, 0 이면 잠그지 않는다)
 *                          잠긴 계정(USER_STATUS = LOCKED)은 비밀번호가 맞아도 403 ACCOUNT_UNAVAILABLE 이며
 *                          관리자가 어드민 사용자 관리에서 잠금 해제한다.
 *       - remember-me-days : 자동 로그인(로그인 상태 유지) 유지 기간(일). 자동 로그인할 때마다 이 기간만큼 다시 늘어난다.
 *                            (기본 14, 0 이면 자동 로그인을 쓰지 않는다)
 * </pre>
 * @Author iwlee
 * @Since 2026.11.25
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.25        iwlee               최초 생성
 * 2026.11.25        iwlee               자동 로그인 유지 기간(remember-me-days) 추가
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * 2026.11.26        iwlee               패키지 이동 (base.config → base.properties, config 에는 *Config 클래스만 둔다)
 * </pre>
 */
@Validated
@ConfigurationProperties(prefix = "board.auth")
public record BoardAuthProperties(
	@DefaultValue("5") @Min(0) @Max(100) int maxLoginFail,
	@DefaultValue("14") @Min(0) @Max(365) int rememberMeDays) {

	/**
	 * 자동 로그인을 쓰는지 알려 준다.
	 * @return {@code remember-me-days} 가 0 보다 크면 true
	 */
	public boolean rememberMeEnabled() {
		return rememberMeDays > 0;
	}
}
