package com.example.board.domain;

import com.example.base.domain.BaseVo;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * BoardFileVo.java
 * @Description
 * <pre>
 *     게시글 첨부 파일 VO (TB_BOARD_FILE)
 *     서버 저장 위치(저장 경로, 변경 파일명)는 응답에 노출하지 않는다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.07
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.07        iwlee               최초 생성
 * 2026.11.08        iwlee               공통 컬럼(CREATED_BY/UPDATED_BY) 적용, 작성자명은 TB_BOARD_USER 조인
 * 2026.11.09        iwlee               공통 컬럼을 BaseVo 로 이관 (응답에는 등록일시만 노출)
 * </pre>
 */
@Getter
@Setter
@ToString(callSuper = true)
@NoArgsConstructor
@JsonIgnoreProperties({"createdBy", "updatedAt", "updatedBy"})
@Schema(description = "첨부 파일")
public class BoardFileVo extends BaseVo {

	@Schema(description = "첨부 파일 ID")
	private Long fileId;

	@Schema(description = "게시글 ID")
	private Long postId;

	@Schema(description = "원본 파일명")
	private String originFileName;

	/** 변경(저장) 파일명. UNIX Epoch 초 + 원본 확장자 (예: 1786665605.txt) */
	@JsonIgnore
	private String storedFileName;

	@JsonIgnore
	private String fileExt;

	@Schema(description = "파일 크기 (bytes)")
	private Long fileSize;

	@JsonIgnore
	private String contentType;

	/** 저장 경로. 업로드 루트(board.file.upload-dir) 기준 상대 경로 (예: 2026/11/07) */
	@JsonIgnore
	private String filePath;
}
