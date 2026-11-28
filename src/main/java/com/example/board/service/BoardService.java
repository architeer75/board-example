package com.example.board.service;

import java.util.List;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

import com.example.base.domain.PagingVo;
import com.example.base.progress.ProgressListener;
import com.example.base.utils.ExcelUtils.ExcelRow;
import com.example.board.domain.BoardCommentVo;
import com.example.board.domain.BoardFileVo;
import com.example.board.domain.BoardPostDeleteResultVo;
import com.example.board.domain.BoardPostExcelVo;
import com.example.board.domain.BoardPostVo;
import com.example.board.domain.BoardSearchVo;

/**
 * BoardService.java
 * @Description
 * <pre>
 *     게시판 서비스 인터페이스
 * </pre>
 * @Author iwlee
 * @Since 2026.11.02
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.02        iwlee               최초 생성
 * 2026.11.07        iwlee               게시글 첨부 파일 등록/다운로드 추가
 * 2026.11.10        iwlee               붙박이글 목록 조회 추가
 * 2026.11.10        iwlee               엑셀 다운로드용 게시글 목록 조회 추가
 * 2026.11.11        iwlee               엑셀 업로드(게시글 일괄 등록) 추가 (관리자 전용)
 * 2026.11.11        iwlee               게시글 삭제를 논리 삭제로 변경, 여러 건 삭제 추가 (관리자 전용)
 * 2026.11.12        iwlee               엑셀 다운로드를 관리자 전용으로 변경
 * 2026.11.13        iwlee               메서드 설명 주석 보완
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * 2026.11.26        iwlee               답글(답변 게시글) 규칙 추가, 붙박이글 등록을 관리자 전용으로 변경
 * 2026.11.26        iwlee               붙박이글 답글 금지 규칙 설명 추가
 * 2026.11.26        iwlee               비밀글 비밀번호 확인 추가
 * 2026.11.27        iwlee               목록 페이지를 원글 + 답글 행 수로 자름
 * </pre>
 */
public interface BoardService {

	/**
	 * 게시글 목록을 조회한다. (검색·정렬·페이지, 붙박이글·삭제된 글 제외) 붙박이글은 getPinnedPosts 로 따로 조회한다.
	 * 원글 바로 아래에 답글 행을 펼치고 원글 + 답글 행 수로 페이지를 자른다. (총 건수도 원글 + 답글, 페이지 경계에서 나뉠 수 있다)
	 * 검색은 원글이나 답글 중 하나라도 맞으면 그 원글과 답글 전체를 찾는다.
	 * @param searchVo 검색 조건
	 * @return 게시글 목록 한 페이지
	 */
	PagingVo<BoardPostVo> getPosts(BoardSearchVo searchVo);

	/**
	 * 엑셀 다운로드용 게시글 목록 : 화면 목록과 같이 붙박이글을 맨 위에 두고, 검색 조건·정렬에 맞는 글을 페이지 없이 모두 담는다.
	 * 전체 건수가 board.excel.max-rows 를 넘으면 조회하지 않고 EXCEL_ROW_LIMIT_EXCEEDED 를 던진다.
	 * 관리자(USER_ROLE = ADMIN)만 쓸 수 있다. 아니면 403 ADMIN_ONLY
	 * @param searchVo 검색 조건 (페이지는 쓰지 않는다)
	 * @return 붙박이글을 맨 위에 둔 게시글 목록 (전체)
	 */
	List<BoardPostVo> getPostsForExcel(BoardSearchVo searchVo);

	/** 엑셀 업로드(양식 다운로드 포함)는 관리자(USER_ROLE = ADMIN)만 쓸 수 있다. 아니면 403 ADMIN_ONLY */
	void checkExcelUploadPermission();

	/**
	 * 엑셀 업로드 1단계 : 업로드 파일을 읽어 검증한다. (관리자 전용, DB 를 쓰지 않는다)
	 * 파일·양식·건수(board.excel.upload.max-rows)·값 중 하나라도 잘못되면 아무것도 돌려주지 않고 예외를 던진다.
	 * @param file 업로드한 xlsx 파일
	 * @return 검증을 통과한 행 목록
	 */
	List<ExcelRow<BoardPostExcelVo>> readPostsExcel(MultipartFile file);

	/**
	 * 엑셀 업로드 2단계 : 검증된 행을 MyBatis Batch 로 한 트랜잭션에 등록한다. (하나라도 실패하면 모두 롤백)
	 * board.excel.upload.batch-size 건씩 DB 로 보낼 때마다 listener 에 진행 상황을 알린다.
	 * 붙박이글(공지 Y)이 최대 건수를 넘으면 해당 행 오류(ExcelValidationException)를 던진다.
	 * @param rows 검증을 통과한 행 목록 (readPostsExcel 결과)
	 * @param listener 진행 상황을 받을 리스너
	 * @return 등록한 게시글 수
	 */
	int createPostsFromExcel(List<ExcelRow<BoardPostExcelVo>> rows, ProgressListener listener);

	/**
	 * 붙박이글 목록을 조회한다. (모든 페이지 맨 위에 고정, 최대 5건) 각 붙박이글의 답글은 replies 에 붙인다.
	 * @return 붙박이글 목록 (작성일 내림차순)
	 */
	List<BoardPostVo> getPinnedPosts();

	/**
	 * 게시글을 첨부 파일 목록과 함께 조회하고 조회수를 1 올린다. 없거나 삭제된 글이면 404 POST_NOT_FOUND
	 * 볼 수 없는 비밀글이면 조회수를 올리지 않고 403 SECRET_POST_LOCKED (작성자·관리자·답글의 원글 작성자·비밀번호를 맞힌 사용자만 본다)
	 * @param postId 게시글 ID
	 * @return 게시글 상세
	 */
	BoardPostVo getPost(Long postId);

	/**
	 * 게시글을 등록한다. parentPostId 가 있으면 그 원글의 답글로 등록한다.
	 * secret 이면 비밀글로 등록하며 비밀번호(숫자 네 자리)가 없으면 400 SECRET_PASSWORD_REQUIRED
	 *   - 원글이 없거나 삭제되었으면 404 POST_NOT_FOUND, 원글이 답글이면 400 REPLY_TO_REPLY_NOT_ALLOWED,
	 *     원글이 붙박이글이면 400 REPLY_TO_PINNED_NOT_ALLOWED
	 *   - 답글을 붙박이글로 등록하면 400 REPLY_PINNED_NOT_ALLOWED
	 *   - 붙박이글은 관리자만 등록할 수 있고(403 ADMIN_ONLY), 이미 최대 건수이면 409 PINNED_LIMIT_EXCEEDED
	 * @param post 등록할 게시글
	 * @param files 첨부 파일 목록 (없으면 null 또는 빈 목록)
	 * @return 등록한 게시글 (첨부 파일 목록 포함)
	 */
	BoardPostVo createPost(BoardPostVo post, List<MultipartFile> files);

	/**
	 * 게시글의 제목·내용·붙박이글 여부를 수정한다. (첨부 파일은 그대로) 작성자 본인 또는 관리자만 수정할 수 있다.
	 * 원글(parentPostId)은 바꿀 수 없다. 붙박이글로 바꾸는 것은 관리자만 할 수 있고(403 ADMIN_ONLY),
	 * 답글이면 400 REPLY_PINNED_NOT_ALLOWED, 답글이 달린 글이면 409 PINNED_POST_HAS_REPLIES,
	 * 이미 최대 건수이면 409 PINNED_LIMIT_EXCEEDED
	 * @param postId 게시글 ID
	 * @param post 수정할 값 (제목, 내용, 붙박이글 여부)
	 * @return 수정한 게시글
	 */
	BoardPostVo updatePost(Long postId, BoardPostVo post);

	/**
	 * 게시글을 삭제한다. (논리 삭제 : DELETED_YN = 'Y', 댓글·첨부 파일은 그대로 남고 게시글과 함께 보이지 않는다)
	 * 작성자 본인 또는 관리자만 삭제할 수 있고, 일반 사용자는 댓글(409 POST_HAS_COMMENTS)이나
	 * 답글(409 POST_HAS_REPLY_POSTS)이 달린 게시글을 삭제할 수 없다. 관리자가 원글을 지우면 답글도 함께 지운다.
	 * @param postId 게시글 ID
	 */
	void deletePost(Long postId);

	/**
	 * [관리자] 게시글 여러 건을 한 번에 삭제한다. (논리 삭제, 댓글 유무와 관계없음, 원글의 답글도 함께 삭제)
	 * 이미 삭제된 글이나 없는 글은 건너뛰며, 결과에 요청 건수와 실제 삭제 건수를 담는다. 관리자가 아니면 403 ADMIN_ONLY
	 * @param postIds 삭제할 게시글 ID 목록
	 * @return 삭제 결과 (요청한 건수, 실제로 삭제한 건수)
	 */
	BoardPostDeleteResultVo deletePosts(List<Long> postIds);

	/**
	 * 게시글의 첨부 파일 정보를 조회한다. 다른 게시글의 파일이거나 삭제된 게시글의 파일이면 404 FILE_NOT_FOUND
	 * @param postId 게시글 ID
	 * @param fileId 첨부 파일 ID
	 * @return 첨부 파일 정보
	 */
	BoardFileVo getFile(Long postId, Long fileId);

	/**
	 * 비밀글 비밀번호를 확인한다. 비밀글이 아니거나 비밀번호 없이 볼 수 있는 사용자(작성자·관리자·원글 작성자)면 그대로 통과한다.
	 * 맞으면 호출한 쪽(컨트롤러)이 이 세션에서 그 글을 열어 둔다. 틀리면 403 SECRET_PASSWORD_MISMATCH, 없는 글이면 404 POST_NOT_FOUND
	 * @param postId 게시글 ID
	 * @param password 입력한 비밀번호 (숫자 네 자리)
	 */
	void verifySecretPassword(Long postId, String password);

	/**
	 * 첨부 파일 내용을 저장소에서 읽는다.
	 * @param file 첨부 파일 정보 (getFile 결과)
	 * @return 파일 리소스
	 */
	Resource loadFile(BoardFileVo file);

	/**
	 * 게시글의 댓글 목록을 트리 순서(부모 다음에 자식)로 조회한다.
	 * @param postId 게시글 ID
	 * @return 댓글 목록
	 */
	List<BoardCommentVo> getComments(Long postId);

	/**
	 * 댓글을 등록한다. parentId 를 주면 대댓글이며 최대 6단계다. (넘으면 COMMENT_DEPTH_EXCEEDED)
	 * @param postId 게시글 ID
	 * @param comment 등록할 댓글 (내용, 부모 댓글 ID)
	 * @return 등록한 댓글
	 */
	BoardCommentVo createComment(Long postId, BoardCommentVo comment);

	/**
	 * 댓글 내용을 수정한다. 작성자 본인 또는 관리자만 수정할 수 있다.
	 * @param postId 게시글 ID
	 * @param commentId 댓글 ID
	 * @param comment 수정할 내용
	 * @return 수정한 댓글
	 */
	BoardCommentVo updateComment(Long postId, Long commentId, BoardCommentVo comment);

	/**
	 * 댓글을 삭제한다. 작성자 본인 또는 관리자만 삭제할 수 있다.
	 * 하위 댓글이 있으면 일반 사용자는 409 COMMENT_HAS_REPLIES, 관리자는 하위 댓글까지 함께 삭제한다.
	 * @param postId 게시글 ID
	 * @param commentId 댓글 ID
	 */
	void deleteComment(Long postId, Long commentId);
}
