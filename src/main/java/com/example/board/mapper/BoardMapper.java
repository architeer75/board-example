package com.example.board.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.example.board.domain.BoardCommentVo;
import com.example.board.domain.BoardFileVo;
import com.example.board.domain.BoardPostVo;
import com.example.board.domain.BoardSearchVo;

/**
 * BoardMapper.java
 * @Description
 * <pre>
 *     게시판 MyBatis 매퍼 (SQL: sqlmap/{mysql,postgresql}/board/BoardMapper.xml)
 * </pre>
 * @Author iwlee
 * @Since 2026.11.02
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.02        iwlee               최초 생성
 * 2026.11.07        iwlee               첨부 파일 SQL 추가
 * 2026.11.08        iwlee               공통 컬럼(CREATED_BY/UPDATED_BY) 적용, 작성자명은 TB_BOARD_USER 조인
 * 2026.11.09        iwlee               로그인 적용으로 작성자명 → 사용자 임시 쿼리 제거
 * 2026.11.09        iwlee               게시글의 댓글 일괄 삭제 추가 (관리자 게시글 삭제)
 * 2026.11.09        iwlee               댓글과 하위 댓글 삭제 추가 (관리자 댓글 삭제)
 * 2026.11.10        iwlee               붙박이글 목록/건수 조회 추가
 * 2026.11.10        iwlee               엑셀 다운로드용 게시글 목록 조회 추가
 * 2026.11.11        iwlee               게시글 삭제를 논리 삭제(DELETED_YN)로 변경, 여러 건 삭제 추가
 *                                       (게시글 물리 삭제·댓글 일괄 삭제·첨부 파일 정보 삭제 제거)
 * 2026.11.13        iwlee               selectPostWriter 추가, 댓글·하위 댓글 건수를 EXISTS(existsCommentByPost/existsReply)로 변경
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * 2026.11.26        iwlee               답글 조회·검사·함께 삭제 추가
 * 2026.11.26        iwlee               비밀글 열람 검사용 조회 추가
 * 2026.11.27        iwlee               답글 건수 조회를 목록 총 건수에도 쓰도록 이름 변경 (selectReplyPostsCnt)
 * 2026.11.27        iwlee               붙박이글 검사 잠금(lockPinnedPosts) 추가 (PostgreSQL 권고 잠금)
 * 2026.11.27        iwlee               SQL 위치를 DB 별 폴더(sqlmap/{mysql,postgresql})로 변경
 * </pre>
 */
@Mapper
public interface BoardMapper {

	/**
	 * 검색 조건·정렬·페이지로 게시글 목록을 조회한다. (삭제된 글·붙박이글 제외)
	 * 원글 바로 아래에 답글 행을 펼치고, 원글 + 답글 행 수로 페이지를 자른다.
	 * @param searchVo 검색 조건
	 * @return 게시글 목록 (한 페이지, 답글은 parentPostId 가 있는 행)
	 */
	List<BoardPostVo> selectPosts(BoardSearchVo searchVo);

	/**
	 * 검색 조건에 맞는 게시글 수를 센다. (삭제된 글·붙박이글 제외)
	 * @param searchVo 검색 조건 (정렬·페이지는 쓰지 않는다)
	 * @return 게시글 수
	 */
	long selectPostsCnt(BoardSearchVo searchVo);

	/**
	 * 엑셀 다운로드용으로 selectPosts 와 같은 조건·정렬의 게시글을 페이지 없이 모두 조회한다. (붙박이글 제외)
	 * @param searchVo 검색 조건 (페이지는 쓰지 않는다)
	 * @return 게시글 목록 (전체)
	 */
	List<BoardPostVo> selectPostsForExcel(BoardSearchVo searchVo);

	/**
	 * 붙박이글 목록을 작성일 내림차순(최신 글 먼저)으로 조회한다. 검색·페이지와 관계없이 전체를 조회한다.
	 * @return 붙박이글 목록
	 */
	List<BoardPostVo> selectPinnedPosts();

	/**
	 * 원글들의 답글을 한 번에 조회한다. (원글 ID, 등록 순)
	 * @param parentPostIds 원글 ID 목록 (비어 있으면 호출하지 않는다)
	 * @return 삭제되지 않은 답글 목록
	 */
	List<BoardPostVo> selectReplyPosts(@Param("parentPostIds") List<Long> parentPostIds);

	/**
	 * 엑셀 다운로드용으로 검색 조건에 맞는 원글의 답글 전체를 조회한다.
	 * @param searchVo 검색 조건 (selectPostsForExcel 과 같다)
	 * @return 삭제되지 않은 답글 목록 (원글 ID, 등록 순)
	 */
	List<BoardPostVo> selectReplyPostsForExcel(BoardSearchVo searchVo);

	/**
	 * 검색 조건에 맞는 원글의 답글 건수를 조회한다. (목록 총 건수, 엑셀 최대 행 수 검사)
	 * @param searchVo 검색 조건 (selectPostsCnt 와 같다)
	 * @return 답글 건수
	 */
	long selectReplyPostsCnt(BoardSearchVo searchVo);

	/**
	 * 붙박이글 등록·지정 검사를 트랜잭션 끝까지 한 번에 하나씩만 하도록 잠근다. selectPinnedCntForUpdate 바로 앞에서 부른다.
	 *   - PostgreSQL : 트랜잭션 권고 잠금(pg_advisory_xact_lock). 갭 잠금이 없어 행 잠금으로는 새 붙박이글 등록을 막지 못하고,
	 *     READ COMMITTED 는 문장마다 새 스냅숏을 쓰므로 잠금과 건수 조회를 다른 문장으로 나눠야 잠금 뒤의 건수를 본다.
	 *   - MySQL : selectPinnedCntForUpdate 의 FOR UPDATE(인덱스 범위 잠금)가 같은 일을 하므로 아무것도 잠그지 않는다.
	 */
	void lockPinnedPosts();

	/**
	 * 붙박이글 건수. 등록/수정 트랜잭션 안에서 FOR UPDATE 로 잠가 동시 등록으로 최대 건수를 넘지 않게 한다.
	 * excludePostId 를 주면 그 게시글은 세지 않는다. (수정 시 자기 자신 제외)
	 * @param excludePostId 세지 않을 게시글 ID (등록이면 null)
	 * @return 붙박이글 건수
	 */
	int selectPinnedCntForUpdate(@Param("excludePostId") Long excludePostId);

	/**
	 * 게시글 한 건을 작성자 이름과 함께 조회한다. (삭제된 글 제외)
	 * @param postId 게시글 ID
	 * @return 게시글, 없거나 삭제된 글이면 null
	 */
	BoardPostVo selectPost(@Param("postId") Long postId);

	/**
	 * 게시글 작성자 ID 를 조회한다. 존재 여부·작성자 확인용으로 본문을 읽지 않는다.
	 * @param postId 게시글 ID
	 * @return 작성자 ID, 삭제된 글·없는 글이면 null
	 */
	String selectPostWriter(@Param("postId") Long postId);

	/**
	 * 답글 규칙 검사용으로 게시글 ID, 원글 ID, 작성자 ID 만 조회한다.
	 * @param postId 게시글 ID
	 * @return 게시글 요약, 삭제된 글·없는 글이면 null
	 */
	BoardPostVo selectPostRef(@Param("postId") Long postId);

	/**
	 * 비밀글 열람 검사용으로 게시글 ID, 원글 ID, 작성자, 비밀글 여부·비밀번호 해시, 원글 작성자를 조회한다.
	 * @param postId 게시글 ID
	 * @return 게시글 요약, 삭제된 글·없는 글이면 null
	 */
	BoardPostVo selectPostAccess(@Param("postId") Long postId);

	/**
	 * 원글에 삭제되지 않은 답글이 있는지 확인한다.
	 * @param postId 원글 ID
	 * @return 답글이 있으면 true
	 */
	boolean existsReplyPost(@Param("postId") Long postId);

	/**
	 * 게시글 조회수를 1 올린다.
	 * @param postId 게시글 ID
	 * @return 바뀐 행 수
	 */
	int updatePostViewCnt(@Param("postId") Long postId);

	/**
	 * 게시글을 등록한다. 생성된 게시글 ID 는 post.postId 에 채운다.
	 * @param post 등록할 게시글
	 * @return 등록한 행 수
	 */
	int insertPost(BoardPostVo post);

	/**
	 * 게시글의 제목·내용과, pinned 가 있으면 붙박이글 여부를 수정한다.
	 * @param post 수정할 값 (게시글 ID, 제목, 내용, 붙박이글 여부)
	 * @return 바뀐 행 수
	 */
	int updatePost(BoardPostVo post);

	/**
	 * 게시글을 논리 삭제한다. (DELETED_YN = 'Y')
	 * @param postId 게시글 ID
	 * @return 바뀐 행 수 (이미 삭제된 글이면 0)
	 */
	int softDeletePost(@Param("postId") Long postId);

	/**
	 * 게시글 여러 건을 논리 삭제한다.
	 * @param postIds 게시글 ID 목록
	 * @return 실제로 삭제 처리한 건수 (이미 삭제된 글·없는 글 제외)
	 */
	int softDeletePosts(@Param("postIds") List<Long> postIds);

	/**
	 * 원글들의 답글을 함께 논리 삭제한다. (관리자가 원글을 지울 때)
	 * @param parentPostIds 원글 ID 목록 (비어 있으면 호출하지 않는다)
	 * @return 함께 삭제한 답글 수
	 */
	int softDeleteReplyPosts(@Param("parentPostIds") List<Long> parentPostIds);

	/**
	 * 게시글에 댓글이 있는지 확인한다.
	 * @param postId 게시글 ID
	 * @return 댓글이 하나라도 있으면 true
	 */
	boolean existsCommentByPost(@Param("postId") Long postId);

	/**
	 * 게시글의 댓글을 트리 순서(SORT_PATH 순, 부모 다음에 자식)로 조회한다.
	 * @param postId 게시글 ID
	 * @return 댓글 목록
	 */
	List<BoardCommentVo> selectComments(@Param("postId") Long postId);

	/**
	 * 댓글 한 건을 조회한다. (삭제된 게시글의 댓글 제외)
	 * @param commentId 댓글 ID
	 * @return 댓글, 없으면 null
	 */
	BoardCommentVo selectComment(@Param("commentId") Long commentId);

	/**
	 * 댓글에 하위 댓글이 있는지 확인한다.
	 * @param commentId 댓글 ID
	 * @return 하위 댓글이 하나라도 있으면 true
	 */
	boolean existsReply(@Param("commentId") Long commentId);

	/**
	 * 댓글을 등록한다. 생성된 댓글 ID 는 comment.commentId 에 채운다.
	 * @param comment 등록할 댓글
	 * @return 등록한 행 수
	 */
	int insertComment(BoardCommentVo comment);

	/**
	 * 댓글의 정렬 경로(SORT_PATH)를 정한다. 등록 후 생성된 댓글 ID 로 경로를 만들어 넣는다.
	 * @param commentId 댓글 ID
	 * @param sortPath 정렬 경로 (부모 경로 + 자기 ID)
	 * @return 바뀐 행 수
	 */
	int updateCommentSortPath(@Param("commentId") Long commentId, @Param("sortPath") String sortPath);

	/**
	 * 댓글 내용을 수정한다.
	 * @param comment 수정할 값 (댓글 ID, 내용)
	 * @return 바뀐 행 수
	 */
	int updateComment(BoardCommentVo comment);

	/**
	 * 댓글 한 건을 삭제한다. (실제 삭제)
	 * @param commentId 댓글 ID
	 * @return 지운 행 수
	 */
	int deleteComment(@Param("commentId") Long commentId);

	/**
	 * 댓글과 그 하위 댓글 전체를 하위 단계부터 삭제한다.
	 * @param postId 게시글 ID
	 * @param sortPath 대상 댓글의 SORT_PATH
	 * @return 지운 행 수
	 */
	int deleteCommentTree(@Param("postId") Long postId, @Param("sortPath") String sortPath);

	/**
	 * 게시글의 첨부 파일 목록을 등록 순으로 조회한다.
	 * @param postId 게시글 ID
	 * @return 첨부 파일 목록
	 */
	List<BoardFileVo> selectFilesByPost(@Param("postId") Long postId);

	/**
	 * 첨부 파일 한 건을 조회한다. (삭제된 게시글의 파일 제외)
	 * @param fileId 첨부 파일 ID
	 * @return 첨부 파일, 없으면 null
	 */
	BoardFileVo selectFile(@Param("fileId") Long fileId);

	/**
	 * 첨부 파일 정보를 등록한다. 생성된 파일 ID 는 file.fileId 에 채운다.
	 * @param file 등록할 첨부 파일 정보
	 * @return 등록한 행 수
	 */
	int insertFile(BoardFileVo file);
}
