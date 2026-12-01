package com.example.board.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;
import org.springframework.core.io.Resource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.example.base.domain.PagingVo;
import com.example.base.domain.UserSessionVo;
import com.example.base.exception.BusinessException;
import com.example.base.exception.ErrorCode;
import com.example.base.exception.ExcelValidationException;
import com.example.base.mybatis.MyBatisBatchExecutor;
import com.example.base.progress.ProgressListener;
import com.example.base.properties.BoardExcelProperties;
import com.example.base.properties.BoardFileProperties;
import com.example.base.utils.ExcelUtils;
import com.example.base.utils.ExcelUtils.ExcelRow;
import com.example.base.utils.ExcelUtils.RowError;
import com.example.base.utils.SessionUtils;
import com.example.board.domain.BoardCommentVo;
import com.example.board.domain.BoardFileVo;
import com.example.board.domain.BoardPostDeleteResultVo;
import com.example.board.domain.BoardPostExcelVo;
import com.example.board.domain.BoardPostVo;
import com.example.board.domain.BoardSearchVo;
import com.example.board.mapper.BoardMapper;
import com.example.board.service.BoardFileStorage;
import com.example.board.service.BoardService;

import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * BoardServiceImpl.java
 * @Description
 * <pre>
 *     게시판 서비스 구현
 * </pre>
 * @Author iwlee
 * @Since 2026.11.28
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.28        iwlee               최초 생성
 * 2026.11.30        iwlee               XxxVo 타입 파라미터 이름을 xxxVo 로 통일
 * 2026.11.30        iwlee               XxxVo 타입 지역 변수 이름을 xxxVo 로 통일
 * 2026.12.01        iwlee               검색 조회자 설정을 BoardSearchVo.applyViewer 로 변경
 * </pre>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BoardServiceImpl implements BoardService {

	/** 붙박이글 최대 건수 */
	static final int MAX_PINNED_POSTS = 5;
	/** 엑셀 업로드 붙박이글 초과 행 오류 메시지 키 ({0}: 최대 건수, {1}: 이미 등록된 건수) */
	static final String MSG_EXCEL_PINNED_LIMIT = "excel.pinned.limit";
	/** 댓글 최대 단계 (TB_BOARD_COMMENT.CK_COMMENT_DEPTH 와 같다) */
	private static final int MAX_COMMENT_DEPTH = 6;
	/** 댓글 트리 정렬 경로(SORT_PATH)의 단계 구분자 */
	private static final String PATH_DELIMITER = "/";
	/** 댓글 트리 정렬 경로의 한 단계 형식 (댓글 ID 10자리, 문자열 정렬이 숫자 순서와 같도록 0 으로 채운다) */
	private static final String PATH_SEGMENT_FORMAT = "%010d";

	private final BoardMapper boardMapper;
	private final BoardFileStorage fileStorage;
	private final BoardFileProperties fileProperties;
	private final BoardExcelProperties excelProperties;
	private final Validator validator;
	private final MyBatisBatchExecutor batchExecutor;
	private final PasswordEncoder passwordEncoder;

	@Override
	@Transactional(readOnly = true)
	public PagingVo<BoardPostVo> getPosts(BoardSearchVo boardSearchVo) {
		boardSearchVo.setKeyword(StringUtils.trimToNull(boardSearchVo.getKeyword()));
		setViewer(boardSearchVo);
		// 원글과 답글을 펼친 행으로 페이지를 자르므로 총 건수도 원글 + 답글이다. (페이지 경계에서 원글과 답글이 나뉠 수 있다)
		List<BoardPostVo> posts = boardMapper.selectPosts(boardSearchVo);
		long totalCount = boardMapper.selectPostsCnt(boardSearchVo) + boardMapper.selectReplyPostsCnt(boardSearchVo);
		return new PagingVo<>(posts, boardSearchVo.getPage(), boardSearchVo.getSize(), totalCount);
	}

	@Override
	@Transactional(readOnly = true)
	public List<BoardPostVo> getPostsForExcel(BoardSearchVo boardSearchVo) {
		checkAdmin();
		boardSearchVo.setKeyword(StringUtils.trimToNull(boardSearchVo.getKeyword()));
		setViewer(boardSearchVo);
		List<BoardPostVo> pinned = boardMapper.selectPinnedPosts();
		Map<Long, List<BoardPostVo>> pinnedReplies = groupByParent(selectReplyPosts(pinned));
		long pinnedReplyCount = pinnedReplies.values().stream().mapToLong(List::size).sum();
		long totalCount = pinned.size() + pinnedReplyCount
			+ boardMapper.selectPostsCnt(boardSearchVo) + boardMapper.selectReplyPostsCnt(boardSearchVo);
		if (totalCount > excelProperties.maxRows()) {
			throw new BusinessException(ErrorCode.EXCEL_ROW_LIMIT_EXCEEDED, excelProperties.maxRows(), totalCount);
		}
		// 목록 화면처럼 원글 바로 아래에 답글을 둔다. (답글은 번호가 없다)
		Map<Long, List<BoardPostVo>> replies = groupByParent(boardMapper.selectReplyPostsForExcel(boardSearchVo));
		List<BoardPostVo> rows = new ArrayList<>((int)totalCount);
		addWithReplies(rows, pinned, pinnedReplies);
		addWithReplies(rows, boardMapper.selectPostsForExcel(boardSearchVo), replies);
		return rows;
	}

	@Override
	public void checkExcelUploadPermission() {
		checkAdmin();
	}

	@Override
	public List<ExcelRow<BoardPostExcelVo>> readPostsExcel(MultipartFile file) {
		checkExcelUploadPermission();
		return ExcelUtils.read(file, BoardPostExcelVo.class, excelProperties.upload().maxRows(), validator);
	}

	/**
	 * 이 트랜잭션은 처음부터 끝까지 Batch 매퍼만 쓴다. (한 트랜잭션에서 SIMPLE/BATCH 를 섞을 수 없다)
	 * 붙박이글 건수 확인(FOR UPDATE 잠금)도 Batch 매퍼로 한다.
	 * @param rows 검증을 통과한 행 목록
	 * @param listener 진행 상황을 받을 리스너
	 * @return 등록한 게시글 수
	 */
	@Override
	@Transactional
	public int createPostsFromExcel(List<ExcelRow<BoardPostExcelVo>> rows, ProgressListener listener) {
		checkExcelUploadPermission();
		BoardMapper batchMapper = batchExecutor.getMapper(BoardMapper.class);
		checkExcelPinnedLimit(rows, batchMapper);

		int inserted = batchExecutor.execute(rows, excelProperties.upload().batchSize(),
			row -> batchMapper.insertPost(row.data().toPost()), listener);
		log.info("엑셀 업로드 게시글 {}건 일괄 등록 (userId={})", inserted, SessionUtils.getUserId().orElse(null));
		return inserted;
	}

	/**
	 * 업로드할 붙박이글(공지 Y)이 남은 자리(MAX_PINNED_POSTS - 기존 붙박이글)보다 많으면,
	 * 남은 자리를 넘는 행부터 공지 열 오류로 알린다. (등록 순서대로 앞 행이 자리를 차지한다)
	 */
	private void checkExcelPinnedLimit(List<ExcelRow<BoardPostExcelVo>> rows, BoardMapper mapper) {
		List<ExcelRow<BoardPostExcelVo>> pinnedRows = rows.stream()
			.filter(row -> Boolean.TRUE.equals(row.data().getPinned()))
			.toList();
		if (pinnedRows.isEmpty()) {
			return;
		}
		mapper.lockPinnedPosts();
		int existing = mapper.selectPinnedCntForUpdate(null);
		int available = Math.max(0, MAX_PINNED_POSTS - existing);
		if (pinnedRows.size() <= available) {
			return;
		}
		String column = ExcelUtils.header(BoardPostExcelVo.class, "pinned");
		List<RowError> errors = pinnedRows.subList(available, pinnedRows.size()).stream()
			.map(row -> RowError.of(row.rowNum(), column, MSG_EXCEL_PINNED_LIMIT,
				"붙박이글은 최대 {0}개까지 등록할 수 있습니다. (이미 {1}개 등록됨)", MAX_PINNED_POSTS, existing))
			.toList();
		throw new ExcelValidationException(errors);
	}

	@Override
	@Transactional(readOnly = true)
	public List<BoardPostVo> getPinnedPosts() {
		List<BoardPostVo> pinned = boardMapper.selectPinnedPosts();
		attachReplies(pinned);
		return pinned;
	}

	/**
	 * 원글들(붙박이글)의 답글을 한 번의 조회로 읽어 원글마다 replies 에 붙인다. (답글이 없으면 빈 목록)
	 * 붙박이글에는 답글을 달 수 없지만, 규칙 이전에 달린 답글이 있으면 보여 준다.
	 * 원글마다 따로 조회하지 않으므로 페이지 크기만큼 쿼리가 늘지 않는다. (N+1 조회 방지)
	 */
	private void attachReplies(List<BoardPostVo> parents) {
		Map<Long, List<BoardPostVo>> replies = groupByParent(selectReplyPosts(parents));
		parents.forEach(parent -> parent.setReplies(replies.getOrDefault(parent.getPostId(), List.of())));
	}

	private List<BoardPostVo> selectReplyPosts(List<BoardPostVo> parents) {
		List<Long> parentIds = parents.stream().map(BoardPostVo::getPostId).filter(Objects::nonNull).toList();
		return parentIds.isEmpty() ? List.of() : boardMapper.selectReplyPosts(parentIds);
	}

	/** 답글을 원글 ID 별로 묶는다. (조회 순서 = 원글 안에서 등록 순을 지킨다) */
	private static Map<Long, List<BoardPostVo>> groupByParent(List<BoardPostVo> replies) {
		return replies.stream().collect(Collectors.groupingBy(BoardPostVo::getParentPostId, Collectors.toList()));
	}

	private static void addWithReplies(List<BoardPostVo> rows, List<BoardPostVo> parents,
		Map<Long, List<BoardPostVo>> replies) {
		for (BoardPostVo boardPostVo : parents) {
			rows.add(boardPostVo);
			rows.addAll(replies.getOrDefault(boardPostVo.getPostId(), List.of()));
		}
	}

	/**
	 * 상세 조회 시 조회수를 1 증가시킨다.
	 * @param postId 게시글 ID
	 * @return 게시글 상세
	 */
	@Override
	@Transactional
	public BoardPostVo getPost(Long postId) {
		BoardPostVo boardPostVo = requirePost(postId);
		// 비밀글을 볼 수 없는 사용자는 조회수를 올리지 않고 403 SECRET_POST_LOCKED (화면은 비밀번호 입력 화면으로 간다)
		checkReadable(boardPostVo);
		boardPostVo.setFiles(boardMapper.selectFilesByPost(postId));
		boardMapper.updatePostViewCnt(postId);
		boardPostVo.setViewCnt(boardPostVo.getViewCnt() + 1);
		return boardPostVo;
	}

	/**
	 * 게시글과 첨부 파일을 등록한다.
	 * 파일은 모두 크기를 검사한 뒤 저장하며, 이후 DB 오류로 롤백되면 저장한 파일도 지운다.
	 * @param boardPostVo 등록할 게시글
	 * @param files 첨부 파일 목록 (없으면 null 또는 빈 목록)
	 * @return 등록한 게시글
	 */
	@Override
	@Transactional
	public BoardPostVo createPost(BoardPostVo boardPostVo, List<MultipartFile> files) {
		List<MultipartFile> uploads = files == null ? List.of()
			: files.stream().filter(f -> f != null && StringUtils.isNotBlank(f.getOriginalFilename())).toList();
		uploads.forEach(this::checkFileSize);
		if (boardPostVo.getParentPostId() != null) {
			checkReplyParent(boardPostVo);
		}
		checkPinned(boardPostVo, null, boardPostVo.getParentPostId() != null);
		prepareSecretPassword(boardPostVo, false);

		boardMapper.insertPost(boardPostVo);

		List<BoardFileVo> stored = new ArrayList<>();
		fileStorage.deleteOnRollback(stored);
		for (MultipartFile upload : uploads) {
			BoardFileVo boardFileVo = fileStorage.store(upload);
			stored.add(boardFileVo);
			boardFileVo.setPostId(boardPostVo.getPostId());
			boardMapper.insertFile(boardFileVo);
		}
		return requirePostWithFiles(boardPostVo.getPostId());
	}

	@Override
	@Transactional
	public BoardPostVo updatePost(Long postId, BoardPostVo boardPostVo) {
		checkOwner(requirePostWriter(postId));
		if (Boolean.TRUE.equals(boardPostVo.getPinned())) {
			BoardPostVo refBoardPostVo = boardMapper.selectPostRef(postId);
			checkPinned(boardPostVo, postId, refBoardPostVo != null && refBoardPostVo.getParentPostId() != null);
		}
		if (Boolean.TRUE.equals(boardPostVo.getSecret()) && StringUtils.isBlank(boardPostVo.getSecretPassword())) {
			// 비밀번호를 비우면 기존 비밀번호를 쓰므로, 이미 비밀글이어야 한다.
			BoardPostVo accessBoardPostVo = boardMapper.selectPostAccess(postId);
			prepareSecretPassword(boardPostVo,
				accessBoardPostVo != null && Boolean.TRUE.equals(accessBoardPostVo.getSecret()));
		} else {
			prepareSecretPassword(boardPostVo, false);
		}
		// 원글은 바꿀 수 없다. (수정 SQL 에 PARENT_POST_ID 가 없다)
		boardPostVo.setParentPostId(null);
		boardPostVo.setPostId(postId);
		boardMapper.updatePost(boardPostVo);
		return requirePostWithFiles(postId);
	}

	/**
	 * 논리 삭제 : 행·댓글·첨부 파일(정보와 물리 파일)은 남기고 DELETED_YN = 'Y' 로만 바꾼다.
	 * 삭제한 시각·사용자는 UPDATED_AT / UPDATED_BY 에 남는다.
	 * @param postId 게시글 ID
	 */
	@Override
	@Transactional
	public void deletePost(Long postId) {
		checkOwner(requirePostWriter(postId));
		// 일반 사용자는 댓글이 달린 게시글을 지울 수 없다. 관리자는 지울 수 있다. (댓글은 게시글과 함께 보이지 않게 된다)
		if (!SessionUtils.isAdmin() && boardMapper.existsCommentByPost(postId)) {
			throw new BusinessException(ErrorCode.POST_HAS_COMMENTS);
		}
		if (!SessionUtils.isAdmin()) {
			// 일반 사용자는 답글이 달린 원글을 지울 수 없다. (답글 작성자의 글이 원글 없이 남지 않게 한다)
			if (boardMapper.existsReplyPost(postId)) {
				throw new BusinessException(ErrorCode.POST_HAS_REPLY_POSTS);
			}
		} else {
			// 관리자가 원글을 지우면 답글도 함께 지운다. (답글이면 지울 답글이 없으므로 0건)
			int replies = boardMapper.softDeleteReplyPosts(List.of(postId));
			if (replies > 0) {
				log.info("관리자 게시글 삭제 [postId={}] 답글 {}건 함께 삭제 (userId={})", postId, replies,
					SessionUtils.getUserId().orElse(null));
			}
		}
		boardMapper.softDeletePost(postId);
	}

	@Override
	@Transactional
	public BoardPostDeleteResultVo deletePosts(List<Long> postIds) {
		checkAdmin();
		List<Long> ids = postIds == null ? List.of()
			: postIds.stream().filter(Objects::nonNull).distinct().toList();
		if (ids.isEmpty()) {
			return new BoardPostDeleteResultVo(0, 0);
		}
		// 원글을 지우기 전에 답글부터 지운다. (결과의 삭제 건수는 요청한 글 기준이며 함께 지운 답글은 로그로만 남긴다)
		int replies = boardMapper.softDeleteReplyPosts(ids);
		int deleted = boardMapper.softDeletePosts(ids);
		log.info("관리자 게시글 일괄 삭제 요청 {}건 중 {}건 삭제, 답글 {}건 함께 삭제 (userId={})", ids.size(), deleted, replies,
			SessionUtils.getUserId().orElse(null));
		return new BoardPostDeleteResultVo(ids.size(), deleted);
	}

	@Override
	@Transactional(readOnly = true)
	public BoardFileVo getFile(Long postId, Long fileId) {
		BoardFileVo boardFileVo = boardMapper.selectFile(fileId);
		if (boardFileVo == null || !postId.equals(boardFileVo.getPostId())) {
			throw new BusinessException(ErrorCode.FILE_NOT_FOUND);
		}
		// 비밀글의 첨부 파일도 본문과 같이 볼 수 있는 사용자만 받는다.
		requireReadablePost(postId);
		return boardFileVo;
	}

	@Override
	@Transactional(readOnly = true)
	public void verifySecretPassword(Long postId, String password) {
		BoardPostVo boardPostVo = boardMapper.selectPostAccess(postId);
		if (boardPostVo == null) {
			throw new BusinessException(ErrorCode.POST_NOT_FOUND);
		}
		if (canReadWithoutPassword(boardPostVo)) {
			return;
		}
		if (StringUtils.isBlank(password) || !passwordEncoder.matches(password, boardPostVo.getSecretPassword())) {
			log.info("비밀글 비밀번호 불일치 [postId={}] (userId={})", postId, SessionUtils.getUserId().orElse(null));
			throw new BusinessException(ErrorCode.SECRET_PASSWORD_MISMATCH);
		}
	}

	@Override
	public Resource loadFile(BoardFileVo boardFileVo) {
		return fileStorage.load(boardFileVo);
	}

	@Override
	@Transactional(readOnly = true)
	public List<BoardCommentVo> getComments(Long postId) {
		requireReadablePost(postId);
		return boardMapper.selectComments(postId);
	}

	@Override
	@Transactional
	public BoardCommentVo createComment(Long postId, BoardCommentVo boardCommentVo) {
		requireReadablePost(postId);

		int depth = 1;
		String parentPath = null;
		if (boardCommentVo.getParentId() != null) {
			BoardCommentVo parentBoardCommentVo = boardMapper.selectComment(boardCommentVo.getParentId());
			if (parentBoardCommentVo == null) {
				throw new BusinessException(ErrorCode.COMMENT_NOT_FOUND);
			}
			if (!postId.equals(parentBoardCommentVo.getPostId())) {
				throw new BusinessException(ErrorCode.PARENT_COMMENT_MISMATCH);
			}
			depth = parentBoardCommentVo.getDepth() + 1;
			if (depth > MAX_COMMENT_DEPTH) {
				throw new BusinessException(ErrorCode.COMMENT_DEPTH_EXCEEDED, MAX_COMMENT_DEPTH);
			}
			parentPath = parentBoardCommentVo.getSortPath();
		}

		boardCommentVo.setPostId(postId);
		boardCommentVo.setDepth(depth);
		boardCommentVo.setSortPath("0");
		boardMapper.insertComment(boardCommentVo);

		// 생성된 ID가 필요하므로 INSERT 이후에 트리 정렬 경로를 확정한다.
		String ownPath = String.format(PATH_SEGMENT_FORMAT, boardCommentVo.getCommentId());
		String sortPath = parentPath == null ? ownPath : parentPath + PATH_DELIMITER + ownPath;
		boardMapper.updateCommentSortPath(boardCommentVo.getCommentId(), sortPath);

		return boardMapper.selectComment(boardCommentVo.getCommentId());
	}

	@Override
	@Transactional
	public BoardCommentVo updateComment(Long postId, Long commentId, BoardCommentVo boardCommentVo) {
		checkOwner(requireComment(postId, commentId).getCreatedBy());
		boardCommentVo.setCommentId(commentId);
		boardMapper.updateComment(boardCommentVo);
		return boardMapper.selectComment(commentId);
	}

	@Override
	@Transactional
	public void deleteComment(Long postId, Long commentId) {
		BoardCommentVo boardCommentVo = requireComment(postId, commentId);
		checkOwner(boardCommentVo.getCreatedBy());
		if (boardMapper.existsReply(commentId)) {
			// 일반 사용자는 하위 댓글이 있는 댓글을 지울 수 없다. 관리자는 하위 댓글까지 함께 지운다.
			if (!SessionUtils.isAdmin()) {
				throw new BusinessException(ErrorCode.COMMENT_HAS_REPLIES);
			}
			int deleted = boardMapper.deleteCommentTree(postId, boardCommentVo.getSortPath());
			log.info("관리자 댓글 삭제 [commentId={}] 하위 댓글 포함 {}건 삭제 (userId={})",
				commentId, deleted, SessionUtils.getUserId().orElse(null));
			return;
		}
		boardMapper.deleteComment(commentId);
	}

	/** 관리자(USER_ROLE = ADMIN) 전용 기능 (엑셀 업로드, 여러 건 삭제). 아니면 403 ADMIN_ONLY */
	private void checkAdmin() {
		if (!SessionUtils.isAdmin()) {
			throw new BusinessException(ErrorCode.ADMIN_ONLY);
		}
	}

	/**
	 * 수정·삭제는 작성자(CREATED_BY) 본인 또는 관리자(USER_ROLE = ADMIN)만 할 수 있다.
	 * 대상이 있는지(404) 먼저 확인한 뒤 호출하며, 댓글 유무 등 업무 규칙(409)보다 먼저 검사한다.
	 * 관리자도 업무 규칙(댓글이 달린 게시글 삭제 불가 등)은 똑같이 따른다.
	 * 관리자가 수정하면 UPDATED_BY 는 관리자 ID 로 남는다. (CommonColumnInterceptor)
	 */
	private void checkOwner(String createdBy) {
		UserSessionVo userSessionVo = SessionUtils.getUserSession().orElse(null);
		if (userSessionVo == null) {
			throw new BusinessException(ErrorCode.NOT_OWNER);
		}
		if (userSessionVo.isAdmin()) {
			return;
		}
		// 사용자 ID 는 DB 에서 대소문자 구분 없이 같은 값이다. (ascii_general_ci)
		if (!userSessionVo.getUserId().equalsIgnoreCase(createdBy)) {
			throw new BusinessException(ErrorCode.NOT_OWNER);
		}
	}

	/**
	 * 답글 등록 규칙 : 원글이 있어야 하고(404 POST_NOT_FOUND), 원글이 답글이면 안 된다(400 REPLY_TO_REPLY_NOT_ALLOWED).
	 * 답글은 한 단계뿐이다. 답글에 대한 의견은 그 답글의 댓글로 단다.
	 * 붙박이글(공지)에는 관리자도 답글을 달 수 없다. (400 REPLY_TO_PINNED_NOT_ALLOWED)
	 */
	private void checkReplyParent(BoardPostVo boardPostVo) {
		BoardPostVo parentBoardPostVo = boardMapper.selectPostRef(boardPostVo.getParentPostId());
		if (parentBoardPostVo == null) {
			throw new BusinessException(ErrorCode.POST_NOT_FOUND);
		}
		if (parentBoardPostVo.getParentPostId() != null) {
			throw new BusinessException(ErrorCode.REPLY_TO_REPLY_NOT_ALLOWED);
		}
		if (Boolean.TRUE.equals(parentBoardPostVo.getPinned())) {
			throw new BusinessException(ErrorCode.REPLY_TO_PINNED_NOT_ALLOWED);
		}
	}

	/**
	 * 붙박이글로 등록·지정할 때의 규칙을 검사한다. (붙박이글로 하지 않으면 검사하지 않는다)
	 *   1. 답글은 붙박이글이 될 수 없다. (400 REPLY_PINNED_NOT_ALLOWED)
	 *   2. 붙박이글은 관리자만 등록·지정한다. (403 ADMIN_ONLY, 화면도 어드민에서만 붙박이글 칸을 보여 준다)
	 *   3. 답글이 달린 글은 붙박이글로 바꿀 수 없다. (409 PINNED_POST_HAS_REPLIES, 붙박이글에는 답글이 없어야 한다)
	 *   4. 최대 건수(MAX_PINNED_POSTS)를 넘지 않아야 한다. (409 PINNED_LIMIT_EXCEEDED)
	 *      건수 조회가 붙박이글 범위를 잠그므로(FOR UPDATE) 동시에 등록해도 최대 건수를 넘지 않는다.
	 *      수정(postId 지정)은 자기 자신을 빼고 센다. 이미 붙박이글인 글을 그대로 수정하는 것은 항상 가능하다.
	 */
	private void checkPinned(BoardPostVo boardPostVo, Long postId, boolean reply) {
		if (!Boolean.TRUE.equals(boardPostVo.getPinned())) {
			return;
		}
		if (reply) {
			throw new BusinessException(ErrorCode.REPLY_PINNED_NOT_ALLOWED);
		}
		checkAdmin();
		if (postId != null && boardMapper.existsReplyPost(postId)) {
			throw new BusinessException(ErrorCode.PINNED_POST_HAS_REPLIES);
		}
		boardMapper.lockPinnedPosts();
		if (boardMapper.selectPinnedCntForUpdate(postId) >= MAX_PINNED_POSTS) {
			throw new BusinessException(ErrorCode.PINNED_LIMIT_EXCEEDED, MAX_PINNED_POSTS);
		}
	}

	/** 목록 검색 조건에 조회 사용자를 채운다. (비밀글 본문 검색 제한, 요청으로 받은 값은 덮어쓴다) */
	private static void setViewer(BoardSearchVo boardSearchVo) {
		boardSearchVo.applyViewer(SessionUtils.getUserId().orElse(null), SessionUtils.isAdmin());
	}

	/**
	 * 비밀글 비밀번호를 저장할 값으로 바꾼다.
	 *   - 비밀글이 아니면 비밀번호를 버린다. (일반 글로 바꾸면 SQL 이 비밀번호를 지운다)
	 *   - 비밀글이면 숫자 네 자리(형식은 {@code @Pattern} 이 검사)를 bcrypt 해시로 바꾼다.
	 *     비밀번호가 없으면 keepExisting(이미 비밀글인 글의 수정)일 때만 기존 비밀번호를 쓰고, 아니면 400 SECRET_PASSWORD_REQUIRED
	 * 네 자리 숫자는 경우의 수가 1만 개뿐이라 평문·단순 해시로 두면 DB 가 유출될 때 바로 풀린다. 그래서 느린 해시(bcrypt)를 쓴다.
	 */
	private void prepareSecretPassword(BoardPostVo boardPostVo, boolean keepExisting) {
		if (!Boolean.TRUE.equals(boardPostVo.getSecret())) {
			boardPostVo.setSecretPassword(null);
			return;
		}
		if (StringUtils.isBlank(boardPostVo.getSecretPassword())) {
			if (!keepExisting) {
				throw new BusinessException(ErrorCode.SECRET_PASSWORD_REQUIRED);
			}
			boardPostVo.setSecretPassword(null);
			return;
		}
		boardPostVo.setSecretPassword(passwordEncoder.encode(boardPostVo.getSecretPassword()));
	}

	/**
	 * 비밀번호 없이 비밀글을 볼 수 있는지 확인한다. 비밀글이 아니면 누구나 본다.
	 * 관리자, 작성자 본인, 답글이면 원글 작성자(질문한 사람이 비밀 답변을 본다), 이 세션에서 비밀번호를 맞힌 사용자가 본다.
	 * 관리자 판단은 SessionUtils.isAdmin() 이므로 자동 로그인 세션의 관리자는 비밀번호를 넣어야 한다.
	 */
	private static boolean canReadWithoutPassword(BoardPostVo boardPostVo) {
		if (!Boolean.TRUE.equals(boardPostVo.getSecret()) || SessionUtils.isAdmin()) {
			return true;
		}
		String userId = SessionUtils.getUserId().orElse(null);
		if (userId != null && (userId.equalsIgnoreCase(boardPostVo.getCreatedBy())
			|| userId.equalsIgnoreCase(boardPostVo.getParentCreatedBy()))) {
			return true;
		}
		return SessionUtils.isSecretPostUnlocked(boardPostVo.getPostId());
	}

	/** 비밀글을 볼 수 없으면 403 SECRET_POST_LOCKED (화면은 비밀번호 입력 화면으로 간다) */
	private static void checkReadable(BoardPostVo boardPostVo) {
		if (!canReadWithoutPassword(boardPostVo)) {
			throw new BusinessException(ErrorCode.SECRET_POST_LOCKED);
		}
	}

	/** 게시글이 있고(404 POST_NOT_FOUND) 볼 수 있는지(403 SECRET_POST_LOCKED) 확인한다. 댓글·첨부 파일에서 쓴다. */
	private void requireReadablePost(Long postId) {
		BoardPostVo boardPostVo = boardMapper.selectPostAccess(postId);
		if (boardPostVo == null) {
			throw new BusinessException(ErrorCode.POST_NOT_FOUND);
		}
		checkReadable(boardPostVo);
	}

	/** multipart 한도와 별개로 서비스에서도 board.file.max-size 를 강제한다. */
	private void checkFileSize(MultipartFile file) {
		if (file.getSize() > fileProperties.maxSize().toBytes()) {
			throw new BusinessException(ErrorCode.FILE_SIZE_EXCEEDED, fileProperties.maxSizeText());
		}
	}

	private BoardPostVo requirePost(Long postId) {
		BoardPostVo boardPostVo = boardMapper.selectPost(postId);
		if (boardPostVo == null) {
			throw new BusinessException(ErrorCode.POST_NOT_FOUND);
		}
		return boardPostVo;
	}

	/** 게시글이 있는지 확인하고 작성자 ID 를 돌려준다. (본문·댓글 수를 읽지 않는다) 없으면 404 POST_NOT_FOUND */
	private String requirePostWriter(Long postId) {
		String writer = boardMapper.selectPostWriter(postId);
		if (writer == null) {
			throw new BusinessException(ErrorCode.POST_NOT_FOUND);
		}
		return writer;
	}

	private BoardPostVo requirePostWithFiles(Long postId) {
		BoardPostVo boardPostVo = requirePost(postId);
		boardPostVo.setFiles(boardMapper.selectFilesByPost(postId));
		return boardPostVo;
	}

	private BoardCommentVo requireComment(Long postId, Long commentId) {
		BoardCommentVo boardCommentVo = boardMapper.selectComment(commentId);
		if (boardCommentVo == null || !postId.equals(boardCommentVo.getPostId())) {
			throw new BusinessException(ErrorCode.COMMENT_NOT_FOUND);
		}
		return boardCommentVo;
	}
}
