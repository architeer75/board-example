package com.example.board.domain;

import java.time.LocalDateTime;
import java.util.List;

import com.example.base.annotation.ExcelColumn;
import com.example.base.domain.BaseVo;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * BoardPostVo.java
 * @Description
 * <pre>
 *     게시글 VO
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
@ToString(callSuper = true)
@NoArgsConstructor
@Schema(description = "게시글")
public class BoardPostVo extends BaseVo {

	@JsonProperty(access = JsonProperty.Access.READ_ONLY)
	@Schema(description = "게시글 ID", accessMode = Schema.AccessMode.READ_ONLY)
	private Long postId;

	/** 목록 번호 : 검색 결과 안에서 등록 순(POST_ID 오름차순)으로 매긴 순번. 목록 조회에서만 채운다. */
	@JsonProperty(access = JsonProperty.Access.READ_ONLY)
	@Schema(description = "목록 번호 (검색 결과 내 등록 순번, 목록 조회 전용)", accessMode = Schema.AccessMode.READ_ONLY)
	@ExcelColumn(header = "번호", order = 1)
	private Long rowNo;

	/**
	 * 원글 ID (TB_BOARD_POST.PARENT_POST_ID). 값이 있으면 답글이다. 등록할 때만 받고 수정으로는 바꿀 수 없다.
	 * 답글에는 답글을 달 수 없고(400 REPLY_TO_REPLY_NOT_ALLOWED) 답글은 붙박이글이 될 수 없다(400 REPLY_PINNED_NOT_ALLOWED).
	 */
	@Schema(description = "원글 ID (답글 등록 시에만, 생략하면 일반 게시글)", example = "12")
	private Long parentPostId;

	@NotBlank
	@Size(max = 200, message = "{valid.size.max}")
	@Schema(description = "제목", example = "퇴근길에 먹은 칼국수가 너무 맛있었어요")
	@ExcelColumn(header = "제목", order = 3, width = 60)
	private String title;

	@NotBlank
	@Size(max = 10000, message = "{valid.size.max}")
	@Schema(description = "내용")
	private String content;

	/** 작성자명 (TB_BOARD_USER.USER_NAME). 작성자는 로그인 사용자이므로 요청으로 받지 않는다. */
	@JsonProperty(access = JsonProperty.Access.READ_ONLY)
	@Schema(description = "작성자 닉네임 (TB_BOARD_USER.USER_NAME)", accessMode = Schema.AccessMode.READ_ONLY)
	@ExcelColumn(header = "작성자", order = 4, width = 18)
	private String writer;

	@JsonProperty(access = JsonProperty.Access.READ_ONLY)
	@Schema(description = "조회수", accessMode = Schema.AccessMode.READ_ONLY)
	@ExcelColumn(header = "조회", order = 7)
	private Integer viewCnt;

	/**
	 * 붙박이글 여부 (TB_BOARD_POST.PINNED_YN = 'Y'). 목록의 모든 페이지 맨 위에 고정되며 최대 5건까지 등록할 수 있다.
	 * 등록 시 생략하면 일반 글, 수정 시 생략하면 기존 값을 유지한다.
	 */
	@Schema(description = "붙박이글 여부 (목록 모든 페이지 상단 고정, 최대 5건)", example = "false")
	@ExcelColumn(header = "공지", order = 2)
	private Boolean pinned;

	/**
	 * 비밀글 여부 (TB_BOARD_POST.SECRET_YN = 'Y'). 본문·댓글·첨부 파일은 작성자, 관리자, 답글이면 원글 작성자,
	 * 비밀번호를 맞힌 사용자만 본다. 제목은 목록에 그대로 보인다. 수정 시 생략하면 기존 값을 유지한다.
	 */
	@Schema(description = "비밀글 여부 (작성자·관리자 외에는 비밀번호를 맞혀야 본문을 본다)", example = "false")
	private Boolean secret;

	/**
	 * 비밀글 비밀번호 : 숫자 네 자리. 요청으로만 받고 응답에는 넣지 않는다. (DB 에는 bcrypt 해시만 저장한다)
	 * 비밀글 등록 시 필수, 비밀글 수정 시 생략하면 기존 비밀번호를 유지한다.
	 */
	@JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
	@Pattern(regexp = "^\\d{4}$", message = "{valid.secret.password}")
	@Schema(description = "비밀글 비밀번호 (숫자 네 자리, 요청 전용)", example = "1234",
		accessMode = Schema.AccessMode.WRITE_ONLY)
	@ToString.Exclude
	private String secretPassword;

	/** 답글이면 원글 작성자 ID (원글 작성자는 비밀 답글을 비밀번호 없이 본다. 내부 판단용, 응답에 넣지 않는다) */
	@JsonIgnore
	@Schema(hidden = true)
	private String parentCreatedBy;

	@JsonProperty(access = JsonProperty.Access.READ_ONLY)
	@Schema(description = "댓글 수", accessMode = Schema.AccessMode.READ_ONLY)
	@ExcelColumn(header = "댓글", order = 6)
	private Integer commentCnt;

	/** 첨부 파일이 있는지 (목록 제목 옆 클립 아이콘). 파일 목록 없이 EXISTS 로만 알아낸다. */
	@JsonProperty(access = JsonProperty.Access.READ_ONLY)
	@Schema(description = "첨부 파일 여부", accessMode = Schema.AccessMode.READ_ONLY)
	private Boolean hasFile;

	/** 답글이면 원글 제목 (상세 응답에만 포함, 원글이 삭제되었으면 null) */
	@JsonProperty(access = JsonProperty.Access.READ_ONLY)
	@Schema(description = "원글 제목 (답글 상세 전용)", accessMode = Schema.AccessMode.READ_ONLY)
	private String parentTitle;

	/** 원글이면 삭제되지 않은 답글 수 (상세 응답에만 포함) */
	@JsonProperty(access = JsonProperty.Access.READ_ONLY)
	@Schema(description = "답글 수 (상세 전용)", accessMode = Schema.AccessMode.READ_ONLY)
	private Integer replyCnt;

	/** 붙박이글 바로 아래에 보여 줄 답글 (붙박이글 응답에만 포함, 등록 순. 일반 목록은 답글을 행으로 펼친다) */
	@JsonProperty(access = JsonProperty.Access.READ_ONLY)
	@Schema(description = "답글 목록 (붙박이글 조회 전용)", accessMode = Schema.AccessMode.READ_ONLY)
	private List<BoardPostVo> replies;

	/** 첨부 파일 (상세/등록/수정 응답에만 포함, 목록 조회에서는 null) */
	@JsonProperty(access = JsonProperty.Access.READ_ONLY)
	@Schema(description = "첨부 파일 목록", accessMode = Schema.AccessMode.READ_ONLY)
	private List<BoardFileVo> files;

	/** 작성일 (BaseVo.createdAt) : 상위 클래스 필드이므로 getter 를 재정의해 이 VO 의 엑셀에만 넣는다. */
	@Override
	@ExcelColumn(header = "작성일", order = 5, width = 20)
	public LocalDateTime getCreatedAt() {
		return super.getCreatedAt();
	}
}
