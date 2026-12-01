package com.example.board.service.impl;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MultipartFile;

import com.example.base.domain.PagingVo;
import com.example.base.domain.UserSessionVo;
import com.example.base.exception.BusinessException;
import com.example.base.exception.ErrorCode;
import com.example.base.exception.ExcelValidationException;
import com.example.base.mybatis.MyBatisBatchExecutor;
import com.example.base.progress.ProgressListener;
import com.example.base.properties.BoardExcelProperties;
import com.example.base.properties.BoardExcelProperties.Upload;
import com.example.base.properties.BoardFileProperties;
import com.example.base.utils.ExcelUtils.ExcelRow;
import com.example.board.domain.BoardCommentVo;
import com.example.board.domain.BoardFileVo;
import com.example.board.domain.BoardPostDeleteResultVo;
import com.example.board.domain.BoardPostExcelVo;
import com.example.board.domain.BoardPostVo;
import com.example.board.domain.BoardSearchVo;
import com.example.board.mapper.BoardMapper;
import com.example.board.service.BoardFileStorage;

import jakarta.validation.Validation;

/**
 * BoardServiceImplTest.java
 * @Description
 * <pre>
 *     게시판 서비스 업무 규칙 단위 테스트 (DB 불필요)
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
 * 2026.12.01        iwlee               검색 조회자 설정을 BoardSearchVo.applyViewer 로 변경
 * </pre>
 */
@ExtendWith(MockitoExtension.class)
class BoardServiceImplTest {

	@Mock
	private BoardMapper boardMapper;

	@Mock
	private BoardFileStorage fileStorage;

	@Mock
	private MyBatisBatchExecutor batchExecutor;

	private final PasswordEncoder passwordEncoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();

	/** 엑셀 업로드 Batch 크기 */
	private static final int UPLOAD_BATCH_SIZE = 2;

	private BoardServiceImpl boardService;

	@BeforeEach
	void setUp() {
		BoardFileProperties properties = new BoardFileProperties(Path.of("uploads"), DataSize.ofMegabytes(10));
		BoardExcelProperties excelProperties = new BoardExcelProperties(3, new Upload(100, UPLOAD_BATCH_SIZE));
		boardService = new BoardServiceImpl(boardMapper, fileStorage, properties, excelProperties,
			Validation.buildDefaultValidatorFactory().getValidator(), batchExecutor, passwordEncoder);
		login(OWNER_ID);
	}

	@AfterEach
	void tearDown() {
		SecurityContextHolder.clearContext();
	}

	private static final String OWNER_ID = "happy_coder";
	private static final String OTHER_ID = "other_user";

	private static void login(String userId) {
		login(userId, "USER");
	}

	private static void login(String userId, String role) {
		UserSessionVo userSessionVo = UserSessionVo.builder().userId(userId).userRole(role).build();
		SecurityContextHolder.getContext().setAuthentication(
			UsernamePasswordAuthenticationToken.authenticated(userSessionVo, null, List.of()));
	}

	private static BoardPostVo postBy(String userId) {
		BoardPostVo boardPostVo = new BoardPostVo();
		boardPostVo.setCreatedBy(userId);
		return boardPostVo;
	}

	private static BoardCommentVo commentBy(String userId, long postId) {
		BoardCommentVo boardCommentVo = new BoardCommentVo();
		boardCommentVo.setPostId(postId);
		boardCommentVo.setCreatedBy(userId);
		return boardCommentVo;
	}

	@Test
	void 본인_여부는_사용자_ID의_대소문자를_구분하지_않는다() {
		login("Happy_Coder");
		when(boardMapper.selectPostWriter(1L)).thenReturn(OWNER_ID);

		boardService.deletePost(1L);

		verify(boardMapper).softDeletePost(1L);
	}

	@Test
	void 다른_사용자의_게시글은_수정할_수_없다() {
		when(boardMapper.selectPostWriter(1L)).thenReturn(OTHER_ID);

		BusinessException ex = assertThrows(BusinessException.class,
			() -> boardService.updatePost(1L, new BoardPostVo()));

		assertEquals(ErrorCode.NOT_OWNER, ex.getErrorCode());
		verify(boardMapper, never()).updatePost(any());
	}

	@Test
	void 다른_사용자의_게시글은_댓글이_없어도_삭제할_수_없다() {
		when(boardMapper.selectPostWriter(1L)).thenReturn(OTHER_ID);

		BusinessException ex = assertThrows(BusinessException.class, () -> boardService.deletePost(1L));

		assertEquals(ErrorCode.NOT_OWNER, ex.getErrorCode());
		verify(boardMapper, never()).softDeletePost(any());
	}

	@Test
	void 다른_사용자의_댓글은_수정하거나_삭제할_수_없다() {
		when(boardMapper.selectComment(5L)).thenReturn(commentBy(OTHER_ID, 1L));

		BusinessException update = assertThrows(BusinessException.class,
			() -> boardService.updateComment(1L, 5L, new BoardCommentVo()));
		BusinessException delete = assertThrows(BusinessException.class,
			() -> boardService.deleteComment(1L, 5L));

		assertEquals(ErrorCode.NOT_OWNER, update.getErrorCode());
		assertEquals(ErrorCode.NOT_OWNER, delete.getErrorCode());
		verify(boardMapper, never()).updateComment(any());
		verify(boardMapper, never()).deleteComment(any());
	}

	@Test
	void 로그인_사용자가_없으면_수정할_수_없다() {
		SecurityContextHolder.clearContext();
		when(boardMapper.selectPostWriter(1L)).thenReturn(OWNER_ID);

		BusinessException ex = assertThrows(BusinessException.class,
			() -> boardService.updatePost(1L, new BoardPostVo()));

		assertEquals(ErrorCode.NOT_OWNER, ex.getErrorCode());
	}

	@Test
	void 관리자는_다른_사용자의_게시글을_수정하고_삭제할_수_있다() {
		login(OTHER_ID, UserSessionVo.ROLE_ADMIN);
		when(boardMapper.selectPostWriter(1L)).thenReturn(OWNER_ID);
		when(boardMapper.selectPost(1L)).thenReturn(postBy(OWNER_ID));
		BoardPostVo boardPostVo = new BoardPostVo();

		boardService.updatePost(1L, boardPostVo);
		boardService.deletePost(1L);

		verify(boardMapper).updatePost(boardPostVo);
		verify(boardMapper).softDeletePost(1L);
	}

	@Test
	void 관리자는_다른_사용자의_댓글을_수정하고_삭제할_수_있다() {
		login(OTHER_ID, UserSessionVo.ROLE_ADMIN);
		when(boardMapper.selectComment(5L)).thenReturn(commentBy(OWNER_ID, 1L));
		BoardCommentVo boardCommentVo = new BoardCommentVo();

		boardService.updateComment(1L, 5L, boardCommentVo);
		boardService.deleteComment(1L, 5L);

		verify(boardMapper).updateComment(boardCommentVo);
		verify(boardMapper).deleteComment(5L);
	}

	@Test
	void 관리자는_댓글이_달린_게시글도_삭제하며_댓글은_지우지_않는다() {
		login(OTHER_ID, UserSessionVo.ROLE_ADMIN);
		when(boardMapper.selectPostWriter(1L)).thenReturn(OWNER_ID);

		boardService.deletePost(1L);

		verify(boardMapper).softDeletePost(1L);
		verify(boardMapper, never()).existsCommentByPost(any());
		verify(boardMapper, never()).deleteComment(any());
		verify(boardMapper, never()).deleteCommentTree(any(), any());
	}

	@Test
	void 본인_댓글은_수정할_수_있다() {
		when(boardMapper.selectComment(5L)).thenReturn(commentBy(OWNER_ID, 1L));
		BoardCommentVo boardCommentVo = new BoardCommentVo();

		boardService.updateComment(1L, 5L, boardCommentVo);

		assertEquals(5L, boardCommentVo.getCommentId());
		verify(boardMapper).updateComment(boardCommentVo);
	}

	@Test
	void 댓글이_달린_게시글은_삭제할_수_없다() {
		when(boardMapper.selectPostWriter(1L)).thenReturn(OWNER_ID);
		when(boardMapper.existsCommentByPost(1L)).thenReturn(true);

		BusinessException ex = assertThrows(BusinessException.class, () -> boardService.deletePost(1L));

		assertEquals(ErrorCode.POST_HAS_COMMENTS, ex.getErrorCode());
		verify(boardMapper, never()).softDeletePost(any());
	}

	@Test
	void 하위_댓글이_있는_댓글은_삭제할_수_없다() {
		when(boardMapper.selectComment(5L)).thenReturn(commentBy(OWNER_ID, 1L));
		when(boardMapper.existsReply(5L)).thenReturn(true);

		BusinessException ex = assertThrows(BusinessException.class, () -> boardService.deleteComment(1L, 5L));

		assertEquals(ErrorCode.COMMENT_HAS_REPLIES, ex.getErrorCode());
		verify(boardMapper, never()).deleteComment(any());
		verify(boardMapper, never()).deleteCommentTree(any(), any());
	}

	@Test
	void 관리자는_하위_댓글이_있는_댓글을_하위_댓글과_함께_삭제한다() {
		login(OTHER_ID, UserSessionVo.ROLE_ADMIN);
		BoardCommentVo boardCommentVo = commentBy(OWNER_ID, 1L);
		boardCommentVo.setSortPath("0000000001/0000000005");
		when(boardMapper.selectComment(5L)).thenReturn(boardCommentVo);
		when(boardMapper.existsReply(5L)).thenReturn(true);

		boardService.deleteComment(1L, 5L);

		verify(boardMapper).deleteCommentTree(1L, "0000000001/0000000005");
		verify(boardMapper, never()).deleteComment(any());
	}

	@Test
	void 없거나_삭제된_게시글에는_댓글을_조회_등록하거나_게시글을_수정_삭제할_수_없다() {
		// selectPostWriter·selectPostAccess 는 삭제된 글(DELETED_YN = 'Y')도 null 을 돌려준다.
		when(boardMapper.selectPostWriter(1L)).thenReturn(null);

		List<BusinessException> errors = List.of(
			assertThrows(BusinessException.class, () -> boardService.getComments(1L)),
			assertThrows(BusinessException.class, () -> boardService.createComment(1L, new BoardCommentVo())),
			assertThrows(BusinessException.class, () -> boardService.updatePost(1L, new BoardPostVo())),
			assertThrows(BusinessException.class, () -> boardService.deletePost(1L)));

		errors.forEach(ex -> assertEquals(ErrorCode.POST_NOT_FOUND, ex.getErrorCode()));
		verify(boardMapper, never()).selectPost(any());
		verify(boardMapper, never()).insertComment(any());
		verify(boardMapper, never()).updatePost(any());
		verify(boardMapper, never()).softDeletePost(any());
	}

	@Test
	void 댓글은_6단계를_초과할_수_없다() {
		BoardCommentVo parentBoardCommentVo = new BoardCommentVo();
		parentBoardCommentVo.setPostId(1L);
		parentBoardCommentVo.setDepth(6);
		when(boardMapper.selectPostAccess(1L)).thenReturn(postBy(OWNER_ID));
		when(boardMapper.selectComment(7L)).thenReturn(parentBoardCommentVo);

		BoardCommentVo requestBoardCommentVo = new BoardCommentVo();
		requestBoardCommentVo.setParentId(7L);

		BusinessException ex = assertThrows(BusinessException.class,
			() -> boardService.createComment(1L, requestBoardCommentVo));

		assertEquals(ErrorCode.COMMENT_DEPTH_EXCEEDED, ex.getErrorCode());
		assertArrayEquals(new Object[] {6}, ex.getMessageArgs());
		verify(boardMapper, never()).insertComment(any());
	}

	@Test
	void 대댓글은_부모_단계에_1을_더하고_부모_경로를_이어받는다() {
		BoardCommentVo parentBoardCommentVo = new BoardCommentVo();
		parentBoardCommentVo.setPostId(1L);
		parentBoardCommentVo.setDepth(2);
		parentBoardCommentVo.setSortPath("0000000001/0000000007");
		when(boardMapper.selectPostAccess(1L)).thenReturn(postBy(OWNER_ID));
		when(boardMapper.selectComment(7L)).thenReturn(parentBoardCommentVo);
		doAnswer(invocation -> {
			BoardCommentVo insertedBoardCommentVo = invocation.getArgument(0);
			insertedBoardCommentVo.setCommentId(9L);
			return 1;
		}).when(boardMapper).insertComment(any(BoardCommentVo.class));
		when(boardMapper.selectComment(9L)).thenReturn(new BoardCommentVo());

		BoardCommentVo requestBoardCommentVo = new BoardCommentVo();
		requestBoardCommentVo.setParentId(7L);
		requestBoardCommentVo.setContent("대댓글");
		requestBoardCommentVo.setWriter("테스터");
		boardService.createComment(1L, requestBoardCommentVo);

		assertEquals(3, requestBoardCommentVo.getDepth());
		verify(boardMapper).updateCommentSortPath(9L, "0000000001/0000000007/0000000009");
	}

	@Test
	void 최대_크기를_초과한_첨부_파일이_있으면_게시글을_등록하지_않는다() {
		MultipartFile small = new MockMultipartFile("files", "작은파일.txt", "text/plain", new byte[10]);
		MultipartFile big = new MockMultipartFile("files", "큰파일.zip", "application/zip",
			new byte[(int)DataSize.ofMegabytes(10).toBytes() + 1]);

		BusinessException ex = assertThrows(BusinessException.class,
			() -> boardService.createPost(new BoardPostVo(), List.of(small, big)));

		assertEquals(ErrorCode.FILE_SIZE_EXCEEDED, ex.getErrorCode());
		assertArrayEquals(new Object[] {"10MB"}, ex.getMessageArgs());
		verify(boardMapper, never()).insertPost(any());
		verify(fileStorage, never()).store(any());
	}

	@Test
	void 첨부_파일은_저장_후_게시글_ID로_등록된다() {
		doAnswer(invocation -> {
			BoardPostVo insertedBoardPostVo = invocation.getArgument(0);
			insertedBoardPostVo.setPostId(3L);
			return 1;
		}).when(boardMapper).insertPost(any(BoardPostVo.class));
		BoardFileVo boardFileVo = new BoardFileVo();
		when(fileStorage.store(any())).thenReturn(boardFileVo);
		when(boardMapper.selectPost(3L)).thenReturn(new BoardPostVo());
		when(boardMapper.selectFilesByPost(3L)).thenReturn(List.of(boardFileVo));

		MultipartFile file = new MockMultipartFile("files", "가나다.txt", "text/plain", "hello".getBytes());
		MultipartFile emptySlot = new MockMultipartFile("files", "", "application/octet-stream", new byte[0]);
		BoardPostVo savedBoardPostVo = boardService.createPost(new BoardPostVo(), List.of(file, emptySlot));

		assertEquals(3L, boardFileVo.getPostId());
		assertEquals(1, savedBoardPostVo.getFiles().size());
		verify(fileStorage).store(file);
		verify(fileStorage, never()).store(emptySlot);
		verify(boardMapper).insertFile(boardFileVo);
	}

	@Test
	void 게시글_삭제는_논리_삭제이며_첨부_파일은_그대로_둔다() {
		when(boardMapper.selectPostWriter(1L)).thenReturn(OWNER_ID);

		boardService.deletePost(1L);

		verify(boardMapper).existsCommentByPost(1L);
		verify(boardMapper).softDeletePost(1L);
		verifyNoInteractions(fileStorage);
	}

	@Test
	void 여러_건_삭제는_관리자만_할_수_있다() {
		BusinessException ex = assertThrows(BusinessException.class, () -> boardService.deletePosts(List.of(1L, 2L)));

		assertEquals(ErrorCode.ADMIN_ONLY, ex.getErrorCode());
		verify(boardMapper, never()).softDeletePosts(any());
	}

	@Test
	void 관리자_여러_건_삭제는_중복을_빼고_한_번에_논리_삭제한다() {
		login(OWNER_ID, UserSessionVo.ROLE_ADMIN);
		when(boardMapper.softDeletePosts(List.of(3L, 1L, 2L))).thenReturn(2); // 1건은 그사이 다른 사람이 삭제

		BoardPostDeleteResultVo boardPostDeleteResultVo = boardService
			.deletePosts(java.util.Arrays.asList(3L, 1L, 3L, null, 2L));

		assertEquals(new BoardPostDeleteResultVo(3, 2), boardPostDeleteResultVo);
		verify(boardMapper, never()).existsCommentByPost(any());
	}

	@Test
	void 관리자_여러_건_삭제에_ID_가_없으면_DB_를_호출하지_않는다() {
		login(OWNER_ID, UserSessionVo.ROLE_ADMIN);

		assertEquals(new BoardPostDeleteResultVo(0, 0), boardService.deletePosts(List.of()));
		verify(boardMapper, never()).softDeletePosts(any());
	}

	private static BoardPostVo pinnedRequest(boolean pinned) {
		BoardPostVo boardPostVo = new BoardPostVo();
		boardPostVo.setPinned(pinned);
		return boardPostVo;
	}

	@Test
	void 붙박이글이_최대_건수이면_붙박이글로_등록할_수_없다() {
		login(OWNER_ID, UserSessionVo.ROLE_ADMIN);
		when(boardMapper.selectPinnedCntForUpdate(null)).thenReturn(BoardServiceImpl.MAX_PINNED_POSTS);

		BusinessException ex = assertThrows(BusinessException.class,
			() -> boardService.createPost(pinnedRequest(true), null));

		assertEquals(ErrorCode.PINNED_LIMIT_EXCEEDED, ex.getErrorCode());
		assertArrayEquals(new Object[] {BoardServiceImpl.MAX_PINNED_POSTS}, ex.getMessageArgs());
		verify(boardMapper, never()).insertPost(any());
	}

	@Test
	void 붙박이글이_최대_건수_미만이면_붙박이글로_등록된다() {
		login(OWNER_ID, UserSessionVo.ROLE_ADMIN);
		BoardPostVo boardPostVo = pinnedRequest(true);
		when(boardMapper.selectPinnedCntForUpdate(null)).thenReturn(BoardServiceImpl.MAX_PINNED_POSTS - 1);
		when(boardMapper.selectPost(any())).thenReturn(new BoardPostVo());

		boardService.createPost(boardPostVo, null);

		// PostgreSQL 은 건수 조회 전에 권고 잠금을 잡아야 동시 등록으로 한도를 넘지 않는다. (MySQL 은 SELECT 1)
		InOrder order = inOrder(boardMapper);
		order.verify(boardMapper).lockPinnedPosts();
		order.verify(boardMapper).selectPinnedCntForUpdate(null);
		order.verify(boardMapper).insertPost(boardPostVo);
	}

	@Test
	void 일반_글은_붙박이글_건수를_확인하지_않는다() {
		when(boardMapper.selectPost(any())).thenReturn(new BoardPostVo());

		boardService.createPost(pinnedRequest(false), null);

		verify(boardMapper, never()).lockPinnedPosts();
		verify(boardMapper, never()).selectPinnedCntForUpdate(any());
	}

	@Test
	void 붙박이글로_수정할_때는_자기_자신을_빼고_최대_건수를_검사한다() {
		login(OWNER_ID, UserSessionVo.ROLE_ADMIN);
		when(boardMapper.selectPostWriter(1L)).thenReturn(OWNER_ID);
		when(boardMapper.selectPinnedCntForUpdate(1L)).thenReturn(BoardServiceImpl.MAX_PINNED_POSTS);

		BusinessException ex = assertThrows(BusinessException.class,
			() -> boardService.updatePost(1L, pinnedRequest(true)));

		assertEquals(ErrorCode.PINNED_LIMIT_EXCEEDED, ex.getErrorCode());
		verify(boardMapper, never()).updatePost(any());
	}

	@Test
	void 일반_사용자는_붙박이글을_등록하거나_붙박이글로_바꿀_수_없다() {
		when(boardMapper.selectPostWriter(1L)).thenReturn(OWNER_ID);

		List<BusinessException> errors = List.of(
			assertThrows(BusinessException.class, () -> boardService.createPost(pinnedRequest(true), null)),
			assertThrows(BusinessException.class, () -> boardService.updatePost(1L, pinnedRequest(true))));

		errors.forEach(ex -> assertEquals(ErrorCode.ADMIN_ONLY, ex.getErrorCode()));
		verify(boardMapper, never()).insertPost(any());
		verify(boardMapper, never()).updatePost(any());
	}

	private static BoardPostVo replyRequest(long parentPostId, boolean pinned) {
		BoardPostVo boardPostVo = pinnedRequest(pinned);
		boardPostVo.setParentPostId(parentPostId);
		return boardPostVo;
	}

	private static BoardPostVo postRef(long postId, Long parentPostId) {
		BoardPostVo boardPostVo = postBy(OWNER_ID);
		boardPostVo.setPostId(postId);
		boardPostVo.setParentPostId(parentPostId);
		return boardPostVo;
	}

	@Test
	void 답글은_원글_ID와_함께_등록된다() {
		BoardPostVo boardPostVo = replyRequest(1L, false);
		when(boardMapper.selectPostRef(1L)).thenReturn(postRef(1L, null));
		when(boardMapper.selectPost(any())).thenReturn(new BoardPostVo());

		boardService.createPost(boardPostVo, null);

		assertEquals(1L, boardPostVo.getParentPostId());
		verify(boardMapper).insertPost(boardPostVo);
	}

	@Test
	void 답글에는_답글을_달_수_없다() {
		when(boardMapper.selectPostRef(2L)).thenReturn(postRef(2L, 1L));

		BusinessException ex = assertThrows(BusinessException.class,
			() -> boardService.createPost(replyRequest(2L, false), null));

		assertEquals(ErrorCode.REPLY_TO_REPLY_NOT_ALLOWED, ex.getErrorCode());
		verify(boardMapper, never()).insertPost(any());
	}

	@Test
	void 없거나_삭제된_원글에는_답글을_달_수_없다() {
		BusinessException ex = assertThrows(BusinessException.class,
			() -> boardService.createPost(replyRequest(9L, false), null));

		assertEquals(ErrorCode.POST_NOT_FOUND, ex.getErrorCode());
		verify(boardMapper, never()).insertPost(any());
	}

	@Test
	void 관리자도_답글을_붙박이글로_등록하거나_바꿀_수_없다() {
		login(OWNER_ID, UserSessionVo.ROLE_ADMIN);
		when(boardMapper.selectPostRef(1L)).thenReturn(postRef(1L, null));
		when(boardMapper.selectPostWriter(2L)).thenReturn(OWNER_ID);
		when(boardMapper.selectPostRef(2L)).thenReturn(postRef(2L, 1L));

		List<BusinessException> errors = List.of(
			assertThrows(BusinessException.class, () -> boardService.createPost(replyRequest(1L, true), null)),
			assertThrows(BusinessException.class, () -> boardService.updatePost(2L, pinnedRequest(true))));

		errors.forEach(ex -> assertEquals(ErrorCode.REPLY_PINNED_NOT_ALLOWED, ex.getErrorCode()));
		verify(boardMapper, never()).selectPinnedCntForUpdate(any());
	}

	@Test
	void 붙박이글에는_관리자도_답글을_달_수_없다() {
		login(OWNER_ID, UserSessionVo.ROLE_ADMIN);
		BoardPostVo boardPostVo = postRef(1L, null);
		boardPostVo.setPinned(true);
		when(boardMapper.selectPostRef(1L)).thenReturn(boardPostVo);

		BusinessException ex = assertThrows(BusinessException.class,
			() -> boardService.createPost(replyRequest(1L, false), null));

		assertEquals(ErrorCode.REPLY_TO_PINNED_NOT_ALLOWED, ex.getErrorCode());
		verify(boardMapper, never()).insertPost(any());
	}

	@Test
	void 답글이_달린_게시글은_붙박이글로_바꿀_수_없다() {
		login(OWNER_ID, UserSessionVo.ROLE_ADMIN);
		when(boardMapper.selectPostWriter(1L)).thenReturn(OWNER_ID);
		when(boardMapper.existsReplyPost(1L)).thenReturn(true);

		BusinessException ex = assertThrows(BusinessException.class,
			() -> boardService.updatePost(1L, pinnedRequest(true)));

		assertEquals(ErrorCode.PINNED_POST_HAS_REPLIES, ex.getErrorCode());
		verify(boardMapper, never()).selectPinnedCntForUpdate(any());
		verify(boardMapper, never()).updatePost(any());
	}

	@Test
	void 수정으로는_원글을_바꿀_수_없다() {
		when(boardMapper.selectPostWriter(1L)).thenReturn(OWNER_ID);
		when(boardMapper.selectPost(1L)).thenReturn(postBy(OWNER_ID));
		BoardPostVo boardPostVo = replyRequest(7L, false);

		boardService.updatePost(1L, boardPostVo);

		assertNull(boardPostVo.getParentPostId());
		verify(boardMapper).updatePost(boardPostVo);
	}

	@Test
	void 답글이_달린_게시글은_삭제할_수_없다() {
		when(boardMapper.selectPostWriter(1L)).thenReturn(OWNER_ID);
		when(boardMapper.existsReplyPost(1L)).thenReturn(true);

		BusinessException ex = assertThrows(BusinessException.class, () -> boardService.deletePost(1L));

		assertEquals(ErrorCode.POST_HAS_REPLY_POSTS, ex.getErrorCode());
		verify(boardMapper, never()).softDeletePost(any());
	}

	@Test
	void 관리자가_원글을_삭제하면_답글도_함께_삭제한다() {
		login(OTHER_ID, UserSessionVo.ROLE_ADMIN);
		when(boardMapper.selectPostWriter(1L)).thenReturn(OWNER_ID);

		boardService.deletePost(1L);

		verify(boardMapper).softDeleteReplyPosts(List.of(1L));
		verify(boardMapper).softDeletePost(1L);
		verify(boardMapper, never()).existsReplyPost(any());
	}

	@Test
	void 관리자_여러_건_삭제는_답글도_함께_삭제한다() {
		login(OWNER_ID, UserSessionVo.ROLE_ADMIN);

		boardService.deletePosts(List.of(1L, 2L));

		verify(boardMapper).softDeleteReplyPosts(List.of(1L, 2L));
		verify(boardMapper).softDeletePosts(List.of(1L, 2L));
	}

	@Test
	void 목록의_총_건수는_원글과_답글을_합한다() {
		BoardSearchVo boardSearchVo = new BoardSearchVo();
		List<BoardPostVo> rows = List.of(postRef(1L, null), postRef(3L, 1L), postRef(2L, null));
		when(boardMapper.selectPosts(boardSearchVo)).thenReturn(rows);
		when(boardMapper.selectPostsCnt(boardSearchVo)).thenReturn(20L);
		when(boardMapper.selectReplyPostsCnt(boardSearchVo)).thenReturn(7L);

		PagingVo<BoardPostVo> pagingVo = boardService.getPosts(boardSearchVo);

		assertEquals(rows, pagingVo.getContent());
		assertEquals(27L, pagingVo.getTotalCount());
		verify(boardMapper, never()).selectReplyPosts(any());
	}

	@Test
	void 붙박이글은_답글을_한_번의_조회로_붙인다() {
		BoardPostVo pinnedBoardPostVo = postRef(1L, null);
		BoardPostVo replyBoardPostVo = postRef(3L, 1L);
		when(boardMapper.selectPinnedPosts()).thenReturn(List.of(pinnedBoardPostVo));
		when(boardMapper.selectReplyPosts(List.of(1L))).thenReturn(List.of(replyBoardPostVo));

		boardService.getPinnedPosts();

		assertEquals(List.of(replyBoardPostVo), pinnedBoardPostVo.getReplies());
	}

	@Test
	void 엑셀_다운로드는_원글_바로_아래에_답글을_둔다() {
		login(OWNER_ID, "ADMIN");
		BoardSearchVo boardSearchVo = new BoardSearchVo();
		BoardPostVo firstBoardPostVo = postRef(1L, null);
		BoardPostVo secondBoardPostVo = postRef(2L, null);
		BoardPostVo replyBoardPostVo = postRef(3L, 1L);
		when(boardMapper.selectPostsCnt(boardSearchVo)).thenReturn(2L);
		when(boardMapper.selectReplyPostsCnt(boardSearchVo)).thenReturn(1L);
		when(boardMapper.selectPostsForExcel(boardSearchVo)).thenReturn(List.of(firstBoardPostVo, secondBoardPostVo));
		when(boardMapper.selectReplyPostsForExcel(boardSearchVo)).thenReturn(List.of(replyBoardPostVo));

		assertEquals(List.of(firstBoardPostVo, replyBoardPostVo, secondBoardPostVo),
			boardService.getPostsForExcel(boardSearchVo));
	}

	private BoardPostVo secretPostBy(long postId, String userId) {
		BoardPostVo boardPostVo = postBy(userId);
		boardPostVo.setPostId(postId);
		boardPostVo.setSecret(true);
		boardPostVo.setViewCnt(0);
		boardPostVo.setSecretPassword(passwordEncoder.encode("1234"));
		return boardPostVo;
	}

	@Test
	void 다른_사용자의_비밀글은_볼_수_없고_조회수도_올리지_않는다() {
		when(boardMapper.selectPost(1L)).thenReturn(secretPostBy(1L, OTHER_ID));

		BusinessException ex = assertThrows(BusinessException.class, () -> boardService.getPost(1L));

		assertEquals(ErrorCode.SECRET_POST_LOCKED, ex.getErrorCode());
		verify(boardMapper, never()).updatePostViewCnt(any());
	}

	@Test
	void 작성자와_관리자는_비밀글을_비밀번호_없이_본다() {
		when(boardMapper.selectPost(1L)).thenReturn(secretPostBy(1L, OWNER_ID));
		boardService.getPost(1L);

		login(OTHER_ID, UserSessionVo.ROLE_ADMIN);
		boardService.getPost(1L);

		verify(boardMapper, times(2)).updatePostViewCnt(1L);
	}

	@Test
	void 원글_작성자는_비밀_답글을_비밀번호_없이_본다() {
		BoardPostVo boardPostVo = secretPostBy(2L, OTHER_ID);
		boardPostVo.setParentPostId(1L);
		boardPostVo.setParentCreatedBy(OWNER_ID);
		when(boardMapper.selectPost(2L)).thenReturn(boardPostVo);

		boardService.getPost(2L);

		verify(boardMapper).updatePostViewCnt(2L);
	}

	@Test
	void 볼_수_없는_비밀글의_댓글과_첨부_파일은_조회할_수_없다() {
		when(boardMapper.selectPostAccess(1L)).thenReturn(secretPostBy(1L, OTHER_ID));
		BoardFileVo boardFileVo = new BoardFileVo();
		boardFileVo.setPostId(1L);
		when(boardMapper.selectFile(3L)).thenReturn(boardFileVo);

		List<BusinessException> errors = List.of(
			assertThrows(BusinessException.class, () -> boardService.getComments(1L)),
			assertThrows(BusinessException.class, () -> boardService.createComment(1L, new BoardCommentVo())),
			assertThrows(BusinessException.class, () -> boardService.getFile(1L, 3L)));

		errors.forEach(ex -> assertEquals(ErrorCode.SECRET_POST_LOCKED, ex.getErrorCode()));
		verify(boardMapper, never()).selectComments(any());
	}

	@Test
	void 비밀글_비밀번호는_숫자_네_자리가_맞아야_통과한다() {
		when(boardMapper.selectPostAccess(1L)).thenReturn(secretPostBy(1L, OTHER_ID));

		boardService.verifySecretPassword(1L, "1234");
		BusinessException ex = assertThrows(BusinessException.class,
			() -> boardService.verifySecretPassword(1L, "4321"));

		assertEquals(ErrorCode.SECRET_PASSWORD_MISMATCH, ex.getErrorCode());
	}

	@Test
	void 비밀글은_비밀번호를_bcrypt_해시로_저장한다() {
		BoardPostVo boardPostVo = new BoardPostVo();
		boardPostVo.setSecret(true);
		boardPostVo.setSecretPassword("1234");
		when(boardMapper.selectPost(any())).thenReturn(new BoardPostVo());

		boardService.createPost(boardPostVo, null);

		assertTrue(boardPostVo.getSecretPassword().startsWith("{bcrypt}"));
		assertTrue(passwordEncoder.matches("1234", boardPostVo.getSecretPassword()));
		verify(boardMapper).insertPost(boardPostVo);
	}

	@Test
	void 비밀번호_없이_비밀글로_등록하거나_바꿀_수_없다() {
		when(boardMapper.selectPostWriter(1L)).thenReturn(OWNER_ID);
		when(boardMapper.selectPostAccess(1L)).thenReturn(postBy(OWNER_ID));
		BoardPostVo boardPostVo = new BoardPostVo();
		boardPostVo.setSecret(true);

		List<BusinessException> errors = List.of(
			assertThrows(BusinessException.class, () -> boardService.createPost(boardPostVo, null)),
			assertThrows(BusinessException.class, () -> boardService.updatePost(1L, boardPostVo)));

		errors.forEach(ex -> assertEquals(ErrorCode.SECRET_PASSWORD_REQUIRED, ex.getErrorCode()));
		verify(boardMapper, never()).insertPost(any());
		verify(boardMapper, never()).updatePost(any());
	}

	@Test
	void 비밀글_수정에서_비밀번호를_비우면_기존_비밀번호를_유지한다() {
		when(boardMapper.selectPostWriter(1L)).thenReturn(OWNER_ID);
		when(boardMapper.selectPostAccess(1L)).thenReturn(secretPostBy(1L, OWNER_ID));
		when(boardMapper.selectPost(1L)).thenReturn(postBy(OWNER_ID));
		BoardPostVo boardPostVo = new BoardPostVo();
		boardPostVo.setSecret(true);

		boardService.updatePost(1L, boardPostVo);

		assertNull(boardPostVo.getSecretPassword());
		verify(boardMapper).updatePost(boardPostVo);
	}

	@Test
	void 목록_검색에는_요청_값_대신_로그인_사용자를_채운다() {
		BoardSearchVo boardSearchVo = new BoardSearchVo();
		boardSearchVo.applyViewer("hacker", true);

		boardService.getPosts(boardSearchVo);

		assertEquals(OWNER_ID, boardSearchVo.getViewerId());
		assertFalse(boardSearchVo.isViewerAdmin());
	}

	@Test
	void 엑셀_다운로드는_관리자만_할_수_있다() {
		BusinessException ex = assertThrows(BusinessException.class,
			() -> boardService.getPostsForExcel(new BoardSearchVo()));

		assertEquals(ErrorCode.ADMIN_ONLY, ex.getErrorCode());
		verifyNoInteractions(boardMapper);
	}

	@Test
	void 엑셀_다운로드는_붙박이글을_맨_위에_두고_검색_결과를_모두_담는다() {
		login(OWNER_ID, "ADMIN");
		BoardSearchVo boardSearchVo = new BoardSearchVo();
		BoardPostVo pinnedBoardPostVo = pinnedRequest(true);
		BoardPostVo normalBoardPostVo = pinnedRequest(false);
		when(boardMapper.selectPinnedPosts()).thenReturn(List.of(pinnedBoardPostVo));
		when(boardMapper.selectPostsCnt(boardSearchVo)).thenReturn(1L);
		when(boardMapper.selectPostsForExcel(boardSearchVo)).thenReturn(List.of(normalBoardPostVo));

		assertEquals(List.of(pinnedBoardPostVo, normalBoardPostVo), boardService.getPostsForExcel(boardSearchVo));
	}

	@Test
	void 엑셀_다운로드_건수가_최대_행_수를_넘으면_조회하지_않는다() {
		login(OWNER_ID, "ADMIN");
		BoardSearchVo boardSearchVo = new BoardSearchVo();
		when(boardMapper.selectPinnedPosts()).thenReturn(List.of(new BoardPostVo()));
		when(boardMapper.selectPostsCnt(boardSearchVo)).thenReturn(3L);

		BusinessException ex = assertThrows(BusinessException.class,
			() -> boardService.getPostsForExcel(boardSearchVo));

		assertEquals(ErrorCode.EXCEL_ROW_LIMIT_EXCEEDED, ex.getErrorCode());
		assertArrayEquals(new Object[] {3, 4L}, ex.getMessageArgs());
		verify(boardMapper, never()).selectPostsForExcel(any());
	}

	private static ExcelRow<BoardPostExcelVo> excelRow(int rowNum, String title, Boolean pinned) {
		BoardPostExcelVo boardPostExcelVo = new BoardPostExcelVo();
		boardPostExcelVo.setTitle(title);
		boardPostExcelVo.setContent(title + " 내용");
		boardPostExcelVo.setPinned(pinned);
		return new ExcelRow<>(rowNum, boardPostExcelVo);
	}

	/** Batch 실행기 mock 이 실제처럼 행마다 action 을 실행하고 처리 건수를 돌려주게 한다. */
	@SuppressWarnings("unchecked")
	private void runBatchForReal() {
		when(batchExecutor.getMapper(BoardMapper.class)).thenReturn(boardMapper);
		when(batchExecutor.execute(any(), anyInt(), any(), any())).thenAnswer(invocation -> {
			List<Object> items = invocation.getArgument(0);
			Consumer<Object> action = invocation.getArgument(2);
			items.forEach(action);
			return items.size();
		});
	}

	@Test
	void 엑셀_업로드는_관리자만_할_수_있다() {
		List<ExcelRow<BoardPostExcelVo>> rows = List.of(excelRow(2, "제목", null));

		assertEquals(ErrorCode.ADMIN_ONLY, assertThrows(BusinessException.class,
			() -> boardService.checkExcelUploadPermission()).getErrorCode());
		assertEquals(ErrorCode.ADMIN_ONLY, assertThrows(BusinessException.class,
			() -> boardService.readPostsExcel(new MockMultipartFile("file", "a.xlsx", null, new byte[0])))
			.getErrorCode());
		assertEquals(ErrorCode.ADMIN_ONLY, assertThrows(BusinessException.class,
			() -> boardService.createPostsFromExcel(rows, ProgressListener.NONE)).getErrorCode());
		verify(batchExecutor, never()).execute(any(), anyInt(), any(), any());
	}

	@Test
	void 관리자_엑셀_업로드는_Batch_매퍼로_행마다_등록한다() {
		login(OWNER_ID, "ADMIN");
		runBatchForReal();
		List<ExcelRow<BoardPostExcelVo>> rows = List.of(
			excelRow(2, "첫 번째", null), excelRow(3, "두 번째", false), excelRow(4, "세 번째", null));

		int inserted = boardService.createPostsFromExcel(rows, ProgressListener.NONE);

		assertEquals(3, inserted);
		verify(batchExecutor).execute(eq(rows), eq(UPLOAD_BATCH_SIZE), any(), eq(ProgressListener.NONE));
		ArgumentCaptor<BoardPostVo> posts = ArgumentCaptor.forClass(BoardPostVo.class);
		verify(boardMapper, org.mockito.Mockito.times(3)).insertPost(posts.capture());
		assertEquals(List.of("첫 번째", "두 번째", "세 번째"),
			posts.getAllValues().stream().map(BoardPostVo::getTitle).toList());
		assertEquals(Boolean.FALSE, posts.getAllValues().get(0).getPinned(), "빈 공지는 일반 글");
		verify(boardMapper, never()).selectPinnedCntForUpdate(any());
	}

	@Test
	void 엑셀_업로드_붙박이글이_남은_자리를_넘으면_넘는_행을_공지_열_오류로_알린다() {
		login(OWNER_ID, "ADMIN");
		when(batchExecutor.getMapper(BoardMapper.class)).thenReturn(boardMapper);
		when(boardMapper.selectPinnedCntForUpdate(null)).thenReturn(BoardServiceImpl.MAX_PINNED_POSTS - 1);
		List<ExcelRow<BoardPostExcelVo>> rows = List.of(
			excelRow(2, "공지 1", true), excelRow(3, "일반", false), excelRow(4, "공지 2", true), excelRow(5, "공지 3", true));

		ExcelValidationException ex = assertThrows(ExcelValidationException.class,
			() -> boardService.createPostsFromExcel(rows, ProgressListener.NONE));

		List<String> errors = new ArrayList<>();
		ex.getErrors().forEach(e -> errors.add(e.row() + "|" + e.column() + "|" + e.message().getCodes()[0]));
		assertEquals(
			List.of("4|공지|" + BoardServiceImpl.MSG_EXCEL_PINNED_LIMIT,
				"5|공지|" + BoardServiceImpl.MSG_EXCEL_PINNED_LIMIT),
			errors, "남은 1자리는 앞 행(2행)이 차지한다");
		assertArrayEquals(new Object[] {BoardServiceImpl.MAX_PINNED_POSTS, BoardServiceImpl.MAX_PINNED_POSTS - 1},
			ex.getErrors().get(0).message().getArguments());
		verify(batchExecutor, never()).execute(any(), anyInt(), any(), any());
	}

	@Test
	void 엑셀_업로드_붙박이글이_남은_자리_안이면_등록한다() {
		login(OWNER_ID, "ADMIN");
		runBatchForReal();
		when(boardMapper.selectPinnedCntForUpdate(null)).thenReturn(BoardServiceImpl.MAX_PINNED_POSTS - 2);

		int inserted = boardService.createPostsFromExcel(
			List.of(excelRow(2, "공지 1", true), excelRow(3, "공지 2", true)), ProgressListener.NONE);

		assertEquals(2, inserted);
		// 일반 등록과 같이 Batch 매퍼로 잠금(PostgreSQL 권고 잠금) → 건수 조회 → 등록 순서로 실행한다.
		InOrder order = inOrder(boardMapper);
		order.verify(boardMapper).lockPinnedPosts();
		order.verify(boardMapper).selectPinnedCntForUpdate(null);
		order.verify(boardMapper, times(2)).insertPost(any());
	}
}
