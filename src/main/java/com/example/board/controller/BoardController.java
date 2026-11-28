package com.example.board.controller;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.context.support.MessageSourceAccessor;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.example.base.domain.ApiResponse;
import com.example.base.domain.PagingVo;
import com.example.base.exception.BusinessException;
import com.example.base.exception.ErrorCode;
import com.example.base.progress.NdjsonProgressStream;
import com.example.base.utils.ExcelUtils;
import com.example.base.utils.ExcelUtils.ExcelRow;
import com.example.base.utils.SessionUtils;
import com.example.board.domain.BoardCommentVo;
import com.example.board.domain.BoardFileVo;
import com.example.board.domain.BoardPostDeleteResultVo;
import com.example.board.domain.BoardPostDeleteVo;
import com.example.board.domain.BoardPostExcelVo;
import com.example.board.domain.BoardPostVo;
import com.example.board.domain.BoardSearchVo;
import com.example.board.domain.BoardSecretVerifyVo;
import com.example.board.service.BoardService;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * BoardController.java
 * @Description
 * <pre>
 *     게시판 컨트롤러
 * </pre>
 * @Author iwlee
 * @Since 2026.11.02
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.02        iwlee               최초 생성
 * 2026.11.07        iwlee               게시글 첨부 파일 등록(multipart)/다운로드 추가
 * 2026.11.09        iwlee               작성자는 로그인 사용자 (writer 입력 제거)
 * 2026.11.09        iwlee               수정·삭제 권한 설명 추가 (본인 또는 관리자)
 * 2026.11.10        iwlee               붙박이글 목록 조회 추가, 등록/수정 시 붙박이글 여부(pinned) 입력
 * 2026.11.10        iwlee               게시글 목록 엑셀 다운로드 추가
 * 2026.11.11        iwlee               게시글 엑셀 업로드(일괄 등록, 진행 상황 스트리밍)와 업로드 양식 다운로드 추가
 * 2026.11.11        iwlee               게시글 삭제를 논리 삭제로 변경, 관리자 여러 건 삭제 추가
 * 2026.11.12        iwlee               엑셀 다운로드를 관리자 전용으로 변경
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * 2026.11.26        iwlee               답글(parentPostId) 등록, 목록·엑셀의 답글, 붙박이글 관리자 전용 설명 추가
 * 2026.11.26        iwlee               붙박이글 답글 금지 오류 설명 추가
 * 2026.11.26        iwlee               비밀글 비밀번호 확인 API, 비밀글 등록·수정·열람 설명 추가
 * 2026.11.27        iwlee               목록 페이지를 원글 + 답글 행 수로 자름 (설명 갱신)
 * </pre>
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/board/v1")
@Tag(name = "Board Controller", description = "게시판 샘플 애플리케이션의 백엔드 REST API 처리를 위한 컨트롤러다.")
public class BoardController {

	/** 엑셀 다운로드 파일명 (뒤에 _yyyyMMdd.xlsx 가 붙는다) */
	private static final String POST_EXCEL_NAME = "게시글_엑셀_다운로드";
	/** 엑셀 업로드 양식 파일명 */
	private static final String POST_EXCEL_TEMPLATE_NAME = "게시글_엑셀_업로드_양식.xlsx";

	private final BoardService boardService;
	private final ObjectMapper objectMapper;
	private final MessageSourceAccessor messageSourceAccessor;

	/**
	 * multipart 게시글 등록의 폼 필드는 입력 항목만 바인딩한다. (files 등 응답 전용 필드 보호)
	 * @param binder "post" 파라미터 바인더
	 */
	@InitBinder("post")
	public void initPostBinder(WebDataBinder binder) {
		binder.setAllowedFields("title", "content", "pinned", "parentPostId", "secret", "secretPassword");
	}

	/**
	 * 검색 조건·정렬·페이지로 게시글 목록을 조회한다. 붙박이글은 목록과 건수에서 빠진다.
	 * @param searchVo 검색 조건 (검색 대상·검색어, 정렬, 페이지)
	 * @return 게시글 목록 한 페이지
	 */
	@GetMapping("/posts")
	@Operation(summary = "01-01. 게시글 목록 조회",
		description = "검색 조건, 정렬, 페이지 정보로 게시글 목록을 조회한다. "
			+ "sort(no|title|writer|createdAt|viewCnt), order(asc|desc) 생략 시 작성일 내림차순(최신 글 먼저)이다. "
			+ "붙박이글은 목록과 건수에서 빠지며 01-01-01 로 따로 조회한다. "
			+ "원글 바로 아래에 답글 행(parentPostId 있음, 등록 순)을 펼치고 원글 + 답글 행 수로 페이지를 자른다. "
			+ "총 건수도 원글 + 답글이며 번호(rowNo)는 원글에만 있다. 원글과 답글이 페이지 경계에서 나뉠 수 있다. "
			+ "검색은 원글이나 답글 중 하나라도 맞으면 그 원글을 찾는다.")
	public ApiResponse<PagingVo<BoardPostVo>> getPosts(@Valid BoardSearchVo searchVo) {
		return ApiResponse.ok(boardService.getPosts(searchVo));
	}

	/**
	 * [관리자 전용] 목록과 같은 검색 조건·정렬로 모든 게시글을 엑셀로 내려받는다. 붙박이글을 맨 위에 둔다.
	 * 건수 검사와 조회를 먼저 끝내 오류는 JSON 으로 응답하고, 그다음 응답 본문에 엑셀을 쓴다.
	 * @param searchVo 검색 조건 (page/size 는 무시한다)
	 * @param response 엑셀 파일을 내려보낼 응답
	 * @throws IOException 응답에 쓰지 못한 경우
	 */
	@GetMapping("/posts/excel")
	@Operation(summary = "01-01-02. 게시글 목록 엑셀 다운로드",
		description = "[관리자 전용] 01-01 과 같은 검색 조건·정렬로 페이지와 관계없이 모든 게시글을 엑셀(xlsx)로 내려받는다. "
			+ "붙박이글을 맨 위에 두고 답글은 원글 바로 아래(번호 없음)에 둔다. 파일명은 게시글_엑셀_다운로드_yyyyMMdd.xlsx 이며 page/size 는 무시한다. "
			+ "전체 건수가 board.excel.max-rows(기본 100,000)를 넘으면 400 EXCEL_ROW_LIMIT_EXCEEDED, "
			+ "관리자가 아니면 403 ADMIN_ONLY 를 반환한다.")
	public void downloadPostsExcel(@Valid BoardSearchVo searchVo, HttpServletResponse response) throws IOException {
		// 건수 검사와 조회를 먼저 끝내야 오류를 JSON 으로 응답할 수 있다. (응답 본문을 쓰기 시작하면 바꿀 수 없다)
		List<BoardPostVo> rows = boardService.getPostsForExcel(searchVo);
		ExcelUtils.download(response, ExcelUtils.fileName(POST_EXCEL_NAME), BoardPostVo.class, rows);
	}

	/**
	 * [관리자 전용] 게시글 일괄 등록용 엑셀 양식을 내려받는다.
	 * @param response 양식을 내려보낼 응답
	 * @throws IOException 응답에 쓰지 못한 경우
	 */
	@GetMapping("/posts/excel/template")
	@Operation(summary = "01-01-03. 게시글 엑셀 업로드 양식 다운로드",
		description = "[관리자 전용] 게시글 일괄 등록용 엑셀 양식(제목, 내용, 공지 헤더만 있는 xlsx)을 내려받는다. "
			+ "헤더 셀 메모에 입력 안내가 있다. 관리자가 아니면 403 ADMIN_ONLY 를 반환한다.")
	public void downloadPostExcelTemplate(HttpServletResponse response) throws IOException {
		boardService.checkExcelUploadPermission();
		ExcelUtils.template(response, POST_EXCEL_TEMPLATE_NAME, BoardPostExcelVo.class);
	}

	/**
	 * [관리자 전용] 업로드 양식에 작성한 xlsx 파일의 게시글을 한 번에 등록한다.
	 * 1) 파일을 검증한다. 실패하면 아직 응답을 쓰기 전이므로 ExceptionAdvice 가 JSON 오류(400, errors[] 행·열·메시지)로 응답한다.
	 * 2) 검증을 통과하면 등록하면서 진행 상황을 NDJSON 한 줄씩 보낸다. 이 뒤의 오류는 상태 코드를 바꿀 수 없으므로
	 *    {@code {"type":"error"}} 줄로 보낸다. (등록은 모두 롤백된다)
	 * @param file 업로드한 xlsx 파일
	 * @param response 진행 상황(NDJSON)을 쓸 응답
	 */
	@PostMapping(value = "/posts/excel/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@Operation(summary = "01-01-04. 게시글 엑셀 업로드 (일괄 등록)",
		description = "[관리자 전용] 업로드 양식(01-01-03)에 작성한 xlsx 파일(file)의 게시글을 한 번에 등록한다. 댓글은 대상이 아니다. "
			+ "검증 실패 시 아무것도 등록하지 않고 400 을 반환한다 : xlsx 가 아님 EXCEL_INVALID_FILE, 양식 헤더 불일치 EXCEL_INVALID_HEADER, "
			+ "데이터 없음 EXCEL_NO_DATA, board.excel.upload.max-rows(기본 100) 초과 EXCEL_UPLOAD_ROW_LIMIT_EXCEEDED, "
			+ "값 오류 EXCEL_VALIDATION_FAILED(errors[] 에 row: 엑셀 행 번호, field: 열 이름, message). "
			+ "검증을 통과하면 200 application/x-ndjson 으로 진행 상황을 한 줄씩 보낸다. "
			+ "{\"type\":\"progress\",\"processed\":10,\"total\":100,\"percent\":10} ... "
			+ "{\"type\":\"done\", ...} 또는 {\"type\":\"error\",\"code\": ...,\"message\": ...}")
	public void uploadPostsExcel(@RequestPart("file") MultipartFile file, HttpServletResponse response) {
		List<ExcelRow<BoardPostExcelVo>> rows = boardService.readPostsExcel(file);

		NdjsonProgressStream progress = new NdjsonProgressStream(response, objectMapper);
		try {
			int inserted = boardService.createPostsFromExcel(rows, progress);
			progress.complete(inserted, rows.size());
		} catch (RuntimeException e) {
			if (!progress.isStarted()) {
				throw e; // 붙박이글 초과 등 등록 전 오류는 평소처럼 JSON 오류로 응답한다.
			}
			ErrorCode code = e instanceof BusinessException be ? be.getErrorCode() : ErrorCode.INTERNAL_ERROR;
			Object[] args = e instanceof BusinessException be ? be.getMessageArgs() : new Object[0];
			log.error("엑셀 업로드 일괄 등록 실패 (모두 롤백)", e);
			try {
				progress.fail(code.name(), messageSourceAccessor.getMessage(code.getMessageKey(), args));
			} catch (RuntimeException sendError) {
				log.warn("엑셀 업로드 오류를 화면에 보내지 못했습니다: {}", sendError.toString());
			}
		}
	}

	/**
	 * 붙박이글 목록(최대 5건)을 작성일 내림차순으로 조회한다. 검색 조건과 관계없다.
	 * @return 붙박이글 목록
	 */
	@GetMapping("/posts/pinned")
	@Operation(summary = "01-01-01. 붙박이글 목록 조회",
		description = "목록의 모든 페이지 맨 위에 고정할 붙박이글(최대 5건)을 작성일 내림차순(최신 글 먼저)으로 조회한다. "
			+ "검색 조건과 무관하며 붙박이글마다 답글을 replies 에 담는다.")
	public ApiResponse<List<BoardPostVo>> getPinnedPosts() {
		return ApiResponse.ok(boardService.getPinnedPosts());
	}

	/**
	 * 게시글을 첨부 파일 목록과 함께 조회하고 조회수를 1 올린다.
	 * @param postId 게시글 ID
	 * @return 게시글 상세
	 */
	@GetMapping("/posts/{postId}")
	@Operation(summary = "01-02. 게시글 상세 조회", description = "게시글을 첨부 파일 목록과 함께 조회하고 조회수를 1 증가시킨다. "
		+ "비밀글은 작성자·관리자·답글의 원글 작성자·비밀번호를 맞힌 사용자(01-02-01)만 볼 수 있고, "
		+ "그 밖에는 조회수를 올리지 않고 403 SECRET_POST_LOCKED 를 반환한다.")
	public ApiResponse<BoardPostVo> getPost(@PathVariable Long postId) {
		return ApiResponse.ok(boardService.getPost(postId));
	}

	/**
	 * 게시글을 등록한다. (JSON, 첨부 파일 없음) parentPostId 를 주면 그 원글의 답글로 등록한다.
	 * @param post 등록할 게시글 (제목, 내용, 붙박이글 여부, 답글이면 원글 ID)
	 * @return 등록한 게시글
	 */
	@PostMapping(value = "/posts", consumes = MediaType.APPLICATION_JSON_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "01-03. 게시글 등록", description = "게시글을 등록한다. (첨부 파일 없음) "
		+ "pinned=true 이면 붙박이글로 등록한다. 붙박이글은 관리자만 등록할 수 있고(403 ADMIN_ONLY) "
		+ "이미 5건이면 409 PINNED_LIMIT_EXCEEDED. parentPostId 를 주면 그 원글의 답글로 등록한다 : "
		+ "원글이 없으면 404 POST_NOT_FOUND, 원글이 답글이면 400 REPLY_TO_REPLY_NOT_ALLOWED, "
		+ "원글이 붙박이글이면 400 REPLY_TO_PINNED_NOT_ALLOWED, "
		+ "답글을 붙박이글로 하면 400 REPLY_PINNED_NOT_ALLOWED. secret=true 면 비밀글로 등록하며 "
		+ "secretPassword(숫자 네 자리)가 없으면 400 SECRET_PASSWORD_REQUIRED, 형식이 틀리면 400 INVALID_INPUT")
	public ApiResponse<BoardPostVo> createPost(@RequestBody @Valid BoardPostVo post) {
		return ApiResponse.ok(boardService.createPost(post, null));
	}

	/**
	 * 게시글을 첨부 파일과 함께 등록한다. (multipart/form-data)
	 * @param post 등록할 게시글 (폼 필드 title, content, pinned, parentPostId)
	 * @param files 첨부 파일 목록 (없으면 null)
	 * @return 등록한 게시글 (첨부 파일 목록 포함)
	 */
	@PostMapping(value = "/posts", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "01-03-01. 게시글 등록 (첨부 파일)",
		description = "multipart/form-data 로 title, content, pinned, parentPostId(답글) 와 첨부 파일(files, 여러 개 가능)을 "
			+ "함께 등록한다. 붙박이글·답글 규칙은 01-03 과 같다. "
			+ "파일 1개당 최대 크기는 board.file.max-size(기본 10MB)이며 초과 시 413 오류를 반환한다.")
	public ApiResponse<BoardPostVo> createPostWithFiles(
		@ModelAttribute("post") @Valid BoardPostVo post,
		@RequestPart(value = "files", required = false) List<MultipartFile> files) {
		return ApiResponse.ok(boardService.createPost(post, files));
	}

	/**
	 * 게시글의 제목·내용·붙박이글 여부를 수정한다. 첨부 파일은 바꾸지 않는다.
	 * @param postId 게시글 ID
	 * @param post 수정할 값 (pinned 를 생략하면 붙박이글 여부는 그대로)
	 * @return 수정한 게시글
	 */
	@PutMapping("/posts/{postId}")
	@Operation(summary = "01-04. 게시글 수정", description = "게시글의 제목과 내용, 붙박이글 여부를 수정한다. 첨부 파일은 변경되지 않는다. "
		+ "pinned 를 생략하면 붙박이글 여부는 그대로다. 붙박이글로 바꾸는 것은 관리자만(403 ADMIN_ONLY), 답글은 안 되며"
		+ "(400 REPLY_PINNED_NOT_ALLOWED), 답글이 달린 글도 안 된다(409 PINNED_POST_HAS_REPLIES). "
		+ "이미 5건이면 409 PINNED_LIMIT_EXCEEDED. 원글(parentPostId)은 바꿀 수 없다. "
		+ "secret 을 생략하면 비밀글 여부 그대로, false 면 일반 글로, true 면 비밀글로 하며 secretPassword 를 비우면 "
		+ "기존 비밀번호를 유지한다. (일반 글을 비밀글로 바꿀 때는 400 SECRET_PASSWORD_REQUIRED)")
	public ApiResponse<BoardPostVo> updatePost(
		@PathVariable Long postId, @RequestBody @Valid BoardPostVo post) {
		return ApiResponse.ok(boardService.updatePost(postId, post));
	}

	/**
	 * 게시글을 논리 삭제한다. 작성자 본인 또는 관리자만 삭제할 수 있다.
	 * @param postId 게시글 ID
	 * @return 성공 응답 (본문 데이터 없음)
	 */
	@DeleteMapping("/posts/{postId}")
	@Operation(summary = "01-05. 게시글 삭제", description = "게시글을 삭제한다. (논리 삭제 : DELETED_YN = 'Y', 댓글·첨부 파일은 "
		+ "남지만 게시글과 함께 조회되지 않는다) 작성자 본인 또는 관리자만 삭제할 수 있다. "
		+ "일반 사용자는 댓글(409 POST_HAS_COMMENTS)이나 답글(409 POST_HAS_REPLY_POSTS)이 달린 게시글을 삭제할 수 없고, "
		+ "관리자는 삭제할 수 있다. 관리자가 원글을 지우면 답글도 함께 지운다.")
	public ApiResponse<Void> deletePost(@PathVariable Long postId) {
		boardService.deletePost(postId);
		return ApiResponse.ok();
	}

	/**
	 * [관리자 전용] 여러 게시글을 한 번에 논리 삭제한다. (댓글 유무와 관계없음, 최대 1,000건)
	 * @param request 삭제할 게시글 ID 목록
	 * @return 삭제 결과 (요청한 건수, 실제로 삭제한 건수)
	 */
	@PostMapping(value = "/posts/delete", consumes = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "01-05-01. 게시글 여러 건 삭제",
		description = "[관리자 전용] postIds 의 게시글을 한 번에 삭제한다. (논리 삭제, 댓글 유무와 관계없음, 최대 1,000건) "
			+ "원글의 답글도 함께 삭제한다. "
			+ "이미 삭제된 글·없는 글은 건너뛰며 응답에 요청 건수(requested)와 실제 삭제 건수(deleted)를 담는다. "
			+ "관리자가 아니면 403 ADMIN_ONLY, postIds 가 비어 있으면 400 INVALID_INPUT")
	public ApiResponse<BoardPostDeleteResultVo> deletePosts(@RequestBody @Valid BoardPostDeleteVo request) {
		return ApiResponse.ok(boardService.deletePosts(request.getPostIds()));
	}

	/**
	 * 비밀글 비밀번호를 확인하고, 맞으면 이 로그인 세션 동안 그 글(상세·댓글·첨부 파일)을 볼 수 있게 한다.
	 * @param postId 게시글 ID
	 * @param request 비밀번호 (숫자 네 자리)
	 * @param httpRequest 요청 (세션에 열어 둔 글을 기록한다)
	 * @return 성공 응답 (본문 데이터 없음, 이어서 01-02 로 상세를 조회한다)
	 */
	@PostMapping(value = "/posts/{postId}/secret/verify", consumes = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "01-02-01. 비밀글 비밀번호 확인",
		description = "다른 사람의 비밀글을 볼 때 비밀번호(숫자 네 자리)를 확인한다. 맞으면 로그아웃·세션 만료 전까지 "
			+ "그 글의 상세·댓글·첨부 파일을 볼 수 있다. 틀리면 403 SECRET_PASSWORD_MISMATCH, 형식 오류 400 INVALID_INPUT, "
			+ "없는 글 404 POST_NOT_FOUND. 비밀글이 아니거나 비밀번호 없이 볼 수 있는 사용자면 그대로 200")
	public ApiResponse<Void> verifySecretPassword(@PathVariable Long postId,
		@RequestBody @Valid BoardSecretVerifyVo request, HttpServletRequest httpRequest) {
		boardService.verifySecretPassword(postId, request.getPassword());
		SessionUtils.unlockSecretPost(httpRequest, postId);
		return ApiResponse.ok();
	}

	/**
	 * 게시글의 첨부 파일을 원본 파일명으로 내려받는다.
	 * @param postId 게시글 ID
	 * @param fileId 첨부 파일 ID
	 * @return 파일 내용 (Content-Disposition: attachment)
	 */
	@GetMapping("/posts/{postId}/files/{fileId}")
	@Operation(summary = "01-06. 첨부 파일 다운로드", description = "게시글의 첨부 파일을 원본 파일명으로 내려받는다. "
		+ "볼 수 없는 비밀글의 파일이면 403 SECRET_POST_LOCKED")
	public ResponseEntity<Resource> downloadFile(@PathVariable Long postId, @PathVariable Long fileId) {
		BoardFileVo file = boardService.getFile(postId, fileId);
		Resource resource = boardService.loadFile(file);
		ContentDisposition disposition = ContentDisposition.attachment()
			.filename(file.getOriginFileName(), StandardCharsets.UTF_8)
			.build();
		return ResponseEntity.ok()
			.contentType(MediaType.APPLICATION_OCTET_STREAM)
			.contentLength(file.getFileSize())
			.header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
			.body(resource);
	}

	/**
	 * 게시글의 댓글을 트리 순서(부모 다음에 자식)로 조회한다.
	 * @param postId 게시글 ID
	 * @return 댓글 목록
	 */
	@GetMapping("/posts/{postId}/comments")
	@Operation(summary = "02-01. 댓글 목록 조회", description = "게시글의 댓글을 트리 순서(부모 다음에 자식)로 조회한다.")
	public ApiResponse<List<BoardCommentVo>> getComments(@PathVariable Long postId) {
		return ApiResponse.ok(boardService.getComments(postId));
	}

	/**
	 * 댓글을 등록한다. parentId 를 지정하면 대댓글이며 최대 6단계까지다.
	 * 댓글은 JSON 으로만 받는다. (파일 첨부 불가, multipart 요청은 415)
	 * @param postId 게시글 ID
	 * @param comment 등록할 댓글 (내용, 부모 댓글 ID)
	 * @return 등록한 댓글
	 */
	@PostMapping(value = "/posts/{postId}/comments", consumes = MediaType.APPLICATION_JSON_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "02-02. 댓글 등록", description = "댓글을 등록한다. parentId를 지정하면 대댓글이며 최대 6단계까지 가능하다. 파일은 첨부할 수 없다.")
	public ApiResponse<BoardCommentVo> createComment(
		@PathVariable Long postId, @RequestBody @Valid BoardCommentVo comment) {
		return ApiResponse.ok(boardService.createComment(postId, comment));
	}

	/**
	 * 댓글 내용을 수정한다. 작성자 본인 또는 관리자만 수정할 수 있다.
	 * @param postId 게시글 ID
	 * @param commentId 댓글 ID
	 * @param comment 수정할 내용
	 * @return 수정한 댓글
	 */
	@PutMapping("/posts/{postId}/comments/{commentId}")
	@Operation(summary = "02-03. 댓글 수정", description = "댓글 내용을 수정한다.")
	public ApiResponse<BoardCommentVo> updateComment(
		@PathVariable Long postId, @PathVariable Long commentId,
		@RequestBody @Valid BoardCommentVo comment) {
		return ApiResponse.ok(boardService.updateComment(postId, commentId, comment));
	}

	/**
	 * 댓글을 삭제한다. 하위 댓글이 있으면 삭제할 수 없고, 관리자는 하위 댓글까지 함께 삭제한다.
	 * @param postId 게시글 ID
	 * @param commentId 댓글 ID
	 * @return 성공 응답 (본문 데이터 없음)
	 */
	@DeleteMapping("/posts/{postId}/comments/{commentId}")
	@Operation(summary = "02-04. 댓글 삭제", description = "댓글을 삭제한다. 작성자 본인 또는 관리자만 삭제할 수 있다. "
		+ "하위 댓글이 있는 댓글은 삭제할 수 없으며, 관리자는 하위 댓글까지 함께 삭제한다.")
	public ApiResponse<Void> deleteComment(@PathVariable Long postId, @PathVariable Long commentId) {
		boardService.deleteComment(postId, commentId);
		return ApiResponse.ok();
	}
}
