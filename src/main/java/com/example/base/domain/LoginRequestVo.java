package com.example.base.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * LoginRequestVo.java
 * @Description
 * <pre>
 *     로그인 요청 VO (로그인·관리자 로그인 API 의 요청 본문)
 *     로그인한 사용자 정보(LoginUserVo), 세션 정보(UserSessionVo)와 헷갈리지 않도록 이름에 Request 를 붙인다.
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
 * 2026.12.01        iwlee               LoginVo → LoginRequestVo 이름 변경
 * </pre>
 */
@Getter
@Setter
@NoArgsConstructor
@ToString
@Schema(description = "로그인 요청")
public class LoginRequestVo {

	@NotBlank
	@Size(max = 30, message = "{valid.size.max}")
	@Schema(description = "사용자 ID = 로그인 ID (대소문자 구분 없음)", example = "system")
	private String userId;

	@NotBlank
	@Size(max = 100, message = "{valid.size.max}")
	@Schema(description = "비밀번호", example = "1")
	@ToString.Exclude
	private String password;

	/** 관리자 로그인(어드민)은 이 값을 무시한다. (관리자 화면은 자동 로그인하지 않는다) */
	@Schema(description = "로그인 상태 유지 (자동 로그인). true 면 자동 로그인 쿠키(BOARD_REMEMBER_ME)를 발급한다.", example = "false")
	private boolean rememberMe;
}
