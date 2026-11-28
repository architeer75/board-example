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
 * @Since 2026.11.02
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.02        iwlee               최초 생성
 * 2026.11.07        iwlee               첨부 파일 업무 규칙 테스트 추가
 * 2026.11.08        iwlee               오류 메시지 검증을 메시지 인자 검증으로 변경 (다국어)
 * 2026.11.08        iwlee               작성자명 → 사용자 ID 변환 테스트 추가
 * 2026.11.09        iwlee               로그인 적용으로 작성자명 변환 테스트 제거
 * 2026.11.09        iwlee               수정·삭제 본인 확인 테스트 추가
 * 2026.11.09        iwlee               관리자 수정·삭제 테스트 추가
 * 2026.11.09        iwlee               관리자는 댓글 달린 게시글도 댓글과 함께 삭제
 * 2026.11.09        iwlee               관리자는 하위 댓글이 있는 댓글도 하위 댓글과 함께 삭제
 * 2026.11.10        iwlee               붙박이글 최대 건수 테스트 추가
 * 2026.11.10        iwlee               엑셀 다운로드 최대 행 수 테스트 추가
 * 2026.11.11        iwlee               엑셀 업로드(관리자 전용, Batch 등록, 붙박이글 초과) 테스트 추가
 * 2026.11.11        iwlee               게시글 논리 삭제, 관리자 여러 건 삭제 테스트로 변경·추가
 * 2026.11.12        iwlee               엑셀 다운로드 관리자 전용 테스트 추가
 * 2026.11.12        iwlee               사용자 ID 를 로그인 ID(문자열)로 변경
 * 2026.11.26        iwlee               설정 클래스 패키지 변경 (base.config → base.properties)
 * 2026.11.26        iwlee               답글 규칙·붙박이글 관리자 전용 테스트 추가
 * 2026.11.26        iwlee               붙박이글 답글 금지 테스트 추가
 * 2026.11.26        iwlee               비밀글(열람 제한, 비밀번호 확인·해시 저장, 검색 사용자) 테스트 추가
 * 2026.11.27        iwlee               목록 총 건수(원글 + 답글)·붙박이글 답글 테스트로 변경
 * 2026.11.27        iwlee               붙박이글 등록 시 잠금(lockPinnedPosts) 후 건수 조회 순서 검증
 * 2026.11.28        iwlee               엑셀 업로드 붙박이글도 잠금 후 건수 조회 순서 검증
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
		UserSessionVo session = UserSessionVo.builder().userId(userId).userRole(role).build();
		SecurityContextHolder.getContext().setAuthentication(
			UsernamePasswordAuthenticationToken.authenticated(session, null, List.of()));
	}

	private static BoardPostVo postBy(String userId) {
		BoardPostVo post = new BoardPostVo();
		post.setCreatedBy(userId);
		return post;
	}

	private static BoardCommentVo commentBy(String userId, long postId) {
		BoardCommentVo comment = new BoardCommentVo();
		comment.setPostId(postId);
		comment.setCreatedBy(userId);
		return comment;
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
		BoardPostVo request = new BoardPostVo();

		boardService.updatePost(1L, request);
		boardService.deletePost(1L);

		verify(boardMapper).updatePost(request);
		verify(boardMapper).softDeletePost(1L);
	}

	@Test
	void 관리자는_다른_사용자의_댓글을_수정하고_삭제할_수_있다() {
		login(OTHER_ID, UserSessionVo.ROLE_ADMIN);
		when(boardMapper.selectComment(5L)).thenReturn(commentBy(OWNER_ID, 1L));
		BoardCommentVo request = new BoardCommentVo();

		boardService.updateComment(1L, 5L, request);
		boardService.deleteComment(1L, 5L);

		verify(boardMapper).updateComment(request);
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
		BoardCommentVo request = new BoardCommentVo();

		boardService.updateComment(1L, 5L, request);

		assertEquals(5L, request.getCommentId());
		verify(boardMapper).updateComment(request);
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
		BoardCommentVo comment = commentBy(OWNER_ID, 1L);
		comment.setSortPath("0000000001/0000000005");
		when(boardMapper.selectComment(5L)).thenReturn(comment);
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
		BoardCommentVo parent = new BoardCommentVo();
		parent.setPostId(1L);
		parent.setDepth(6);
		when(boardMapper.selectPostAccess(1L)).thenReturn(postBy(OWNER_ID));
		when(boardMapper.selectComment(7L)).thenReturn(parent);

		BoardCommentVo request = new BoardCommentVo();
		request.setParentId(7L);

		BusinessException ex = assertThrows(BusinessException.class, () -> boardService.createComment(1L, request));

		assertEquals(ErrorCode.COMMENT_DEPTH_EXCEEDED, ex.getErrorCode());
		assertArrayEquals(new Object[] {6}, ex.getMessageArgs());
		verify(boardMapper, never()).insertComment(any());
	}

	@Test
	void 대댓글은_부모_단계에_1을_더하고_부모_경로를_이어받는다() {
		BoardCommentVo parent = new BoardCommentVo();
		parent.setPostId(1L);
		parent.setDepth(2);
		parent.setSortPath("0000000001/0000000007");
		when(boardMapper.selectPostAccess(1L)).thenReturn(postBy(OWNER_ID));
		when(boardMapper.selectComment(7L)).thenReturn(parent);
		doAnswer(invocation -> {
			BoardCommentVo inserted = invocation.getArgument(0);
			inserted.setCommentId(9L);
			return 1;
		}).when(boardMapper).insertComment(any(BoardCommentVo.class));
		when(boardMapper.selectComment(9L)).thenReturn(new BoardCommentVo());

		BoardCommentVo request = new BoardCommentVo();
		request.setParentId(7L);
		request.setContent("대댓글");
		request.setWriter("테스터");
		boardService.createComment(1L, request);

		assertEquals(3, request.getDepth());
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
			BoardPostVo inserted = invocation.getArgument(0);
			inserted.setPostId(3L);
			return 1;
		}).when(boardMapper).insertPost(any(BoardPostVo.class));
		BoardFileVo stored = new BoardFileVo();
		when(fileStorage.store(any())).thenReturn(stored);
		when(boardMapper.selectPost(3L)).thenReturn(new BoardPostVo());
		when(boardMapper.selectFilesByPost(3L)).thenReturn(List.of(stored));

		MultipartFile file = new MockMultipartFile("files", "가나다.txt", "text/plain", "hello".getBytes());
		MultipartFile emptySlot = new MockMultipartFile("files", "", "application/octet-stream", new byte[0]);
		BoardPostVo saved = boardService.createPost(new BoardPostVo(), List.of(file, emptySlot));

		assertEquals(3L, stored.getPostId());
		assertEquals(1, saved.getFiles().size());
		verify(fileStorage).store(file);
		verify(fileStorage, never()).store(emptySlot);
		verify(boardMapper).insertFile(stored);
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

		BoardPostDeleteResultVo result = boardService.deletePosts(java.util.Arrays.asList(3L, 1L, 3L, null, 2L));

		assertEquals(new BoardPostDeleteResultVo(3, 2), result);
		verify(boardMapper, never()).existsCommentByPost(any());
	}

	@Test
	void 관리자_여러_건_삭제에_ID_가_없으면_DB_를_호출하지_않는다() {
		login(OWNER_ID, UserSessionVo.ROLE_ADMIN);

		assertEquals(new BoardPostDeleteResultVo(0, 0), boardService.deletePosts(List.of()));
		verify(boardMapper, never()).softDeletePosts(any());
	}

	private static BoardPostVo pinnedRequest(boolean pinned) {
		BoardPostVo post = new BoardPostVo();
		post.setPinned(pinned);
		return post;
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
		BoardPostVo request = pinnedRequest(true);
		when(boardMapper.selectPinnedCntForUpdate(null)).thenReturn(BoardServiceImpl.MAX_PINNED_POSTS - 1);
		when(boardMapper.selectPost(any())).thenReturn(new BoardPostVo());

		boardService.createPost(request, null);

		// PostgreSQL 은 건수 조회 전에 권고 잠금을 잡아야 동시 등록으로 한도를 넘지 않는다. (MySQL 은 SELECT 1)
		InOrder order = inOrder(boardMapper);
		order.verify(boardMapper).lockPinnedPosts();
		order.verify(boardMapper).selectPinnedCntForUpdate(null);
		order.verify(boardMapper).insertPost(request);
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
		BoardPostVo post = pinnedRequest(pinned);
		post.setParentPostId(parentPostId);
		return post;
	}

	private static BoardPostVo postRef(long postId, Long parentPostId) {
		BoardPostVo post = postBy(OWNER_ID);
		post.setPostId(postId);
		post.setParentPostId(parentPostId);
		return post;
	}

	@Test
	void 답글은_원글_ID와_함께_등록된다() {
		BoardPostVo request = replyRequest(1L, false);
		when(boardMapper.selectPostRef(1L)).thenReturn(postRef(1L, null));
		when(boardMapper.selectPost(any())).thenReturn(new BoardPostVo());

		boardService.createPost(request, null);

		assertEquals(1L, request.getParentPostId());
		verify(boardMapper).insertPost(request);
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
		BoardPostVo pinnedParent = postRef(1L, null);
		pinnedParent.setPinned(true);
		when(boardMapper.selectPostRef(1L)).thenReturn(pinnedParent);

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
		BoardPostVo request = replyRequest(7L, false);

		boardService.updatePost(1L, request);

		assertNull(request.getParentPostId());
		verify(boardMapper).updatePost(request);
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
		BoardSearchVo search = new BoardSearchVo();
		List<BoardPostVo> rows = List.of(postRef(1L, null), postRef(3L, 1L), postRef(2L, null));
		when(boardMapper.selectPosts(search)).thenReturn(rows);
		when(boardMapper.selectPostsCnt(search)).thenReturn(20L);
		when(boardMapper.selectReplyPostsCnt(search)).thenReturn(7L);

		PagingVo<BoardPostVo> page = boardService.getPosts(search);

		assertEquals(rows, page.getContent());
		assertEquals(27L, page.getTotalCount());
		verify(boardMapper, never()).selectReplyPosts(any());
	}

	@Test
	void 붙박이글은_답글을_한_번의_조회로_붙인다() {
		BoardPostVo pinned = postRef(1L, null);
		BoardPostVo reply = postRef(3L, 1L);
		when(boardMapper.selectPinnedPosts()).thenReturn(List.of(pinned));
		when(boardMapper.selectReplyPosts(List.of(1L))).thenReturn(List.of(reply));

		boardService.getPinnedPosts();

		assertEquals(List.of(reply), pinned.getReplies());
	}

	@Test
	void 엑셀_다운로드는_원글_바로_아래에_답글을_둔다() {
		login(OWNER_ID, "ADMIN");
		BoardSearchVo search = new BoardSearchVo();
		BoardPostVo first = postRef(1L, null);
		BoardPostVo second = postRef(2L, null);
		BoardPostVo reply = postRef(3L, 1L);
		when(boardMapper.selectPostsCnt(search)).thenReturn(2L);
		when(boardMapper.selectReplyPostsCnt(search)).thenReturn(1L);
		when(boardMapper.selectPostsForExcel(search)).thenReturn(List.of(first, second));
		when(boardMapper.selectReplyPostsForExcel(search)).thenReturn(List.of(reply));

		assertEquals(List.of(first, reply, second), boardService.getPostsForExcel(search));
	}

	private BoardPostVo secretPostBy(long postId, String userId) {
		BoardPostVo post = postBy(userId);
		post.setPostId(postId);
		post.setSecret(true);
		post.setViewCnt(0);
		post.setSecretPassword(passwordEncoder.encode("1234"));
		return post;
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
		BoardPostVo reply = secretPostBy(2L, OTHER_ID);
		reply.setParentPostId(1L);
		reply.setParentCreatedBy(OWNER_ID);
		when(boardMapper.selectPost(2L)).thenReturn(reply);

		boardService.getPost(2L);

		verify(boardMapper).updatePostViewCnt(2L);
	}

	@Test
	void 볼_수_없는_비밀글의_댓글과_첨부_파일은_조회할_수_없다() {
		when(boardMapper.selectPostAccess(1L)).thenReturn(secretPostBy(1L, OTHER_ID));
		BoardFileVo file = new BoardFileVo();
		file.setPostId(1L);
		when(boardMapper.selectFile(3L)).thenReturn(file);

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
		BoardPostVo request = new BoardPostVo();
		request.setSecret(true);
		request.setSecretPassword("1234");
		when(boardMapper.selectPost(any())).thenReturn(new BoardPostVo());

		boardService.createPost(request, null);

		assertTrue(request.getSecretPassword().startsWith("{bcrypt}"));
		assertTrue(passwordEncoder.matches("1234", request.getSecretPassword()));
		verify(boardMapper).insertPost(request);
	}

	@Test
	void 비밀번호_없이_비밀글로_등록하거나_바꿀_수_없다() {
		when(boardMapper.selectPostWriter(1L)).thenReturn(OWNER_ID);
		when(boardMapper.selectPostAccess(1L)).thenReturn(postBy(OWNER_ID));
		BoardPostVo request = new BoardPostVo();
		request.setSecret(true);

		List<BusinessException> errors = List.of(
			assertThrows(BusinessException.class, () -> boardService.createPost(request, null)),
			assertThrows(BusinessException.class, () -> boardService.updatePost(1L, request)));

		errors.forEach(ex -> assertEquals(ErrorCode.SECRET_PASSWORD_REQUIRED, ex.getErrorCode()));
		verify(boardMapper, never()).insertPost(any());
		verify(boardMapper, never()).updatePost(any());
	}

	@Test
	void 비밀글_수정에서_비밀번호를_비우면_기존_비밀번호를_유지한다() {
		when(boardMapper.selectPostWriter(1L)).thenReturn(OWNER_ID);
		when(boardMapper.selectPostAccess(1L)).thenReturn(secretPostBy(1L, OWNER_ID));
		when(boardMapper.selectPost(1L)).thenReturn(postBy(OWNER_ID));
		BoardPostVo request = new BoardPostVo();
		request.setSecret(true);

		boardService.updatePost(1L, request);

		assertNull(request.getSecretPassword());
		verify(boardMapper).updatePost(request);
	}

	@Test
	void 목록_검색에는_요청_값_대신_로그인_사용자를_채운다() {
		BoardSearchVo search = new BoardSearchVo();
		search.setViewerId("hacker");
		search.setViewerAdmin(true);

		boardService.getPosts(search);

		assertEquals(OWNER_ID, search.getViewerId());
		assertFalse(search.isViewerAdmin());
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
		BoardSearchVo search = new BoardSearchVo();
		BoardPostVo pinned = pinnedRequest(true);
		BoardPostVo normal = pinnedRequest(false);
		when(boardMapper.selectPinnedPosts()).thenReturn(List.of(pinned));
		when(boardMapper.selectPostsCnt(search)).thenReturn(1L);
		when(boardMapper.selectPostsForExcel(search)).thenReturn(List.of(normal));

		assertEquals(List.of(pinned, normal), boardService.getPostsForExcel(search));
	}

	@Test
	void 엑셀_다운로드_건수가_최대_행_수를_넘으면_조회하지_않는다() {
		login(OWNER_ID, "ADMIN");
		BoardSearchVo search = new BoardSearchVo();
		when(boardMapper.selectPinnedPosts()).thenReturn(List.of(new BoardPostVo()));
		when(boardMapper.selectPostsCnt(search)).thenReturn(3L);

		BusinessException ex = assertThrows(BusinessException.class, () -> boardService.getPostsForExcel(search));

		assertEquals(ErrorCode.EXCEL_ROW_LIMIT_EXCEEDED, ex.getErrorCode());
		assertArrayEquals(new Object[] {3, 4L}, ex.getMessageArgs());
		verify(boardMapper, never()).selectPostsForExcel(any());
	}

	private static ExcelRow<BoardPostExcelVo> excelRow(int rowNum, String title, Boolean pinned) {
		BoardPostExcelVo vo = new BoardPostExcelVo();
		vo.setTitle(title);
		vo.setContent(title + " 내용");
		vo.setPinned(pinned);
		return new ExcelRow<>(rowNum, vo);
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
