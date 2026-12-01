package com.example.board.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * BoardSecretVerifyVo.java
 * @Description
 * <pre>
 *     비밀글 비밀번호 확인 요청
 *       - 다른 사람의 비밀글을 열 때 비밀번호(숫자 네 자리)를 보낸다. 맞으면 이 로그인 세션 동안 그 글을 볼 수 있다.
 *       - 비밀번호는 로그에 남지 않도록 toString 에서 뺀다.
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
@ToString
@NoArgsConstructor
@Schema(description = "비밀글 비밀번호 확인 요청")
public class BoardSecretVerifyVo {

	@NotBlank
	@Pattern(regexp = "^\\d{4}$", message = "{valid.secret.password}")
	@Schema(description = "비밀글 비밀번호 (숫자 네 자리)", example = "1234")
	@ToString.Exclude
	private String password;
}
