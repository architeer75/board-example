package com.example.board.domain;

import java.io.Serial;

import com.example.base.domain.BaseVo;
import com.fasterxml.jackson.annotation.JsonIgnore;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * AdminUpdateVo.java
 * @Description
 * <pre>
 *     [어드민] 사용자 권한·상태 변경 요청 VO
 *       - 대상 사용자 ID 는 요청 경로(/users/{userId})로 받는다. (본문의 값은 무시한다)
 *       - 수정자(UPDATED_BY)는 CommonColumnInterceptor 가 로그인한 관리자 ID 로 채운다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.28
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.28        iwlee               최초 생성
 * </pre>
 */
@Getter
@Setter
@NoArgsConstructor
@ToString(callSuper = true)
@Schema(description = "[어드민] 사용자 권한·상태 변경")
public class AdminUpdateVo extends BaseVo {

	@Serial
	private static final long serialVersionUID = 2026112502L;

	@JsonIgnore
	@Schema(hidden = true)
	private String userId;

	@NotBlank
	@Pattern(regexp = "^(USER|ADMIN)$")
	@Schema(description = "권한 (USER | ADMIN)", example = "USER")
	private String userRole;

	@NotBlank
	@Pattern(regexp = "^(ACTIVE|LOCKED|WITHDRAWN)$")
	@Schema(description = "상태 (ACTIVE | LOCKED | WITHDRAWN). 정상(ACTIVE)으로 바꾸면 로그인 실패 횟수를 0 으로 돌린다.",
		example = "ACTIVE")
	private String userStatus;

	/** 정상이 아닌 계정을 정상(ACTIVE)으로 바꿀 때 로그인 실패 횟수를 0 으로 돌린다. (서비스가 정한다) */
	@JsonIgnore
	@Schema(hidden = true)
	private boolean resetLoginFail;
}
