package com.example.board.domain;

import com.example.base.annotation.ExcelColumn;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * BoardPostExcelVo.java
 * @Description
 * <pre>
 *     게시글 엑셀 업로드(일괄 등록) 양식의 한 행
 *       - @ExcelColumn 이 업로드 양식의 열(헤더 이름, 순서, 너비, 입력 안내 메모)이다.
 *         업로드할 때는 헤더 이름으로 열을 찾으므로 양식의 헤더 이름을 바꾸면 안 된다.
 *       - 검증 규칙은 화면 등록(BoardPostVo)과 같다. (TB_BOARD_POST.TITLE VARCHAR(200), CONTENT TEXT)
 *       - 작성자는 업로드한 관리자(로그인 사용자)이며, 댓글·첨부 파일은 업로드 대상이 아니다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.28
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.28        iwlee               최초 생성
 * 2026.11.30        iwlee               XxxVo 타입 지역 변수 이름을 xxxVo 로 통일
 * </pre>
 */
@Getter
@Setter
@ToString
@NoArgsConstructor
public class BoardPostExcelVo {

	public static final int MAX_TITLE_LENGTH = 200;
	public static final int MAX_CONTENT_LENGTH = 10_000;

	@NotBlank
	@Size(max = MAX_TITLE_LENGTH, message = "{valid.size.max}")
	@ExcelColumn(header = "제목", order = 1, width = 50, comment = "[필수] 200자 이내")
	private String title;

	@NotBlank
	@Size(max = MAX_CONTENT_LENGTH, message = "{valid.size.max}")
	@ExcelColumn(header = "내용", order = 2, width = 80,
		comment = "[필수] 10,000자 이내\n셀 안에서 줄을 바꾸려면 Alt + Enter")
	private String content;

	/** 붙박이글 여부 : Y / N (빈칸은 N) */
	@ExcelColumn(header = "공지", order = 3, width = 10,
		comment = "[선택] Y : 붙박이글(목록 맨 위 고정, 최대 5개)\nN 또는 빈칸 : 일반 글")
	private Boolean pinned;

	/**
	 * 엑셀 행을 등록용 게시글 VO 로 바꾼다. (공지가 비어 있으면 일반 글)
	 * @return 등록할 게시글
	 */
	public BoardPostVo toPost() {
		BoardPostVo boardPostVo = new BoardPostVo();
		boardPostVo.setTitle(title);
		boardPostVo.setContent(content);
		boardPostVo.setPinned(Boolean.TRUE.equals(pinned));
		return boardPostVo;
	}
}
