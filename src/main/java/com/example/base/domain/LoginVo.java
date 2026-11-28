package com.example.base.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * LoginVo.java
 * @Description
 * <pre>
 *     로그인 요청 VO
 * </pre>
 * @Author iwlee
 * @Since 2026.11.09
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.09        iwlee               최초 생성
 * 2026.11.09        iwlee               com.example.auth 패키지를 com.example.base 로 통합
 * 2026.11.12        iwlee               사용자 ID 를 로그인 ID(문자열)로 변경 (일련번호 USER_ID 제거)
 * 2026.11.25        iwlee               로그인 상태 유지(rememberMe) 추가
 * </pre>
 */
@Getter
@Setter
@NoArgsConstructor
@ToString(exclude = "password")
@Schema(description = "로그인 요청")
public class LoginVo {

	@NotBlank
	@Size(max = 30, message = "{valid.size.max}")
	@Schema(description = "사용자 ID = 로그인 ID (대소문자 구분 없음)", example = "system")
	private String userId;

	@NotBlank
	@Size(max = 100, message = "{valid.size.max}")
	@Schema(description = "비밀번호", example = "1")
	private String password;

	/** 관리자 로그인(어드민)은 이 값을 무시한다. (관리자 화면은 자동 로그인하지 않는다) */
	@Schema(description = "로그인 상태 유지 (자동 로그인). true 면 자동 로그인 쿠키(BOARD_REMEMBER_ME)를 발급한다.", example = "false")
	private boolean rememberMe;
}
