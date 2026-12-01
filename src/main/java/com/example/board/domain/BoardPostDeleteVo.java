package com.example.board.domain;

import java.util.List;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * BoardPostDeleteVo.java
 * @Description
 * <pre>
 *     게시글 여러 건 삭제 요청 (관리자 일괄 삭제)
 *       - 목록 화면에서 체크한 게시글 ID 목록. 한 번에 최대 MAX_POST_IDS 건
 * </pre>
 * @Author iwlee
 * @Since 2026.11.28
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.28        iwlee               최초 생성
 * 2026.12.01        iwlee               메시지 key 변경 (valid.list.notEmpty → valid.list.required)
 * </pre>
 */
@Getter
@Setter
@ToString
@NoArgsConstructor
@Schema(description = "게시글 여러 건 삭제 요청")
public class BoardPostDeleteVo {

	/** 한 번에 삭제할 수 있는 최대 건수 (목록 한 페이지 최대 100건 + 붙박이글 5건보다 넉넉하게) */
	public static final int MAX_POST_IDS = 1000;

	@NotEmpty(message = "{valid.list.required}")
	@Size(max = MAX_POST_IDS, message = "{valid.list.max}")
	@ArraySchema(arraySchema = @Schema(description = "삭제할 게시글 ID 목록 (최대 1,000건)", example = "[101, 102, 103]"))
	private List<@NotNull Long> postIds;
}
