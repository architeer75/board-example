package com.example.board.domain;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * BoardPostDeleteResultVo.java
 * @Description
 * <pre>
 *     게시글 여러 건 삭제 결과
 *       - requested : 요청한 게시글 수 (중복 ID 제외)
 *       - deleted   : 실제로 삭제 처리한 게시글 수. 그사이 다른 사람이 지웠거나 없는 글은 빠지므로 requested 보다 작을 수 있다.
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
@Schema(description = "게시글 여러 건 삭제 결과")
public record BoardPostDeleteResultVo(
	@Schema(description = "요청한 게시글 수 (중복 제외)", example = "3") int requested,
	@Schema(description = "실제로 삭제한 게시글 수 (이미 삭제된 글·없는 글 제외)", example = "3") int deleted) {
}
