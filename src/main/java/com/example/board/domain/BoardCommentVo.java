package com.example.board.domain;

import com.example.base.domain.BaseVo;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * BoardCommentVo.java
 * @Description
 * <pre>
 *     댓글 VO (최대 6단계 계층)
 * </pre>
 * @Author iwlee
 * @Since 2026.11.02
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.02        iwlee               최초 생성
 * 2026.11.08        iwlee               검증 메시지를 메시지소스 키로 지정 (다국어)
 * 2026.11.08        iwlee               공통 컬럼(CREATED_BY/UPDATED_BY) 적용, 작성자명은 TB_BOARD_USER 조인
 * 2026.11.09        iwlee               공통 컬럼을 BaseVo 로 이관, 작성자는 로그인 사용자 (writer 응답 전용)
 * </pre>
 */
@Getter
@Setter
@ToString(callSuper = true)
@NoArgsConstructor
@Schema(description = "댓글")
public class BoardCommentVo extends BaseVo {

	@JsonProperty(access = JsonProperty.Access.READ_ONLY)
	@Schema(description = "댓글 ID", accessMode = Schema.AccessMode.READ_ONLY)
	private Long commentId;

	@JsonProperty(access = JsonProperty.Access.READ_ONLY)
	@Schema(description = "게시글 ID", accessMode = Schema.AccessMode.READ_ONLY)
	private Long postId;

	@Schema(description = "상위 댓글 ID (최상위 댓글이면 생략)")
	private Long parentId;

	@JsonProperty(access = JsonProperty.Access.READ_ONLY)
	@Schema(description = "댓글 단계 (1~6)", accessMode = Schema.AccessMode.READ_ONLY)
	private Integer depth;

	@NotBlank
	@Size(max = 1000, message = "{valid.size.max}")
	@Schema(description = "댓글 내용")
	private String content;

	/** 작성자명 (TB_BOARD_USER.USER_NAME). 작성자는 로그인 사용자이므로 요청으로 받지 않는다. */
	@JsonProperty(access = JsonProperty.Access.READ_ONLY)
	@Schema(description = "작성자 닉네임 (TB_BOARD_USER.USER_NAME)", accessMode = Schema.AccessMode.READ_ONLY)
	private String writer;

	/** 트리 정렬용 경로 (예: 0000000001/0000000007). 응답에는 노출하지 않는다. */
	@JsonIgnore
	private String sortPath;
}
