package com.example.base.exception;

import static org.springframework.http.HttpStatus.*;

import org.springframework.http.HttpStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * ErrorCode.java
 * @Description
 * <pre>
 *     업무 오류 코드 정의
 *       - 오류 코드마다 HTTP 상태와 메시지소스(message/messages*.properties)의 key 를 함께 정한다.
 *         응답의 code 는 상수 이름(POST_NOT_FOUND), message 는 그 key 를 요청 언어로 찾은 문구다.
 *         예: POST_NOT_FOUND → error.post.missing
 *       - key 는 상수 이름에서 만들지 않고 직접 적는다. 메시지 파일의 key 규칙(소문자와 점, 세 단어 이하)을 지키고,
 *         코드에서 key 문자열로 검색해 어느 오류의 문구인지 바로 찾게 하기 위해서다.
 *         (MessageSourceConfigTest 가 key 규칙, 중복, 모든 언어 파일에 있는지 검사한다)
 *       - HTTP 상태는 static import 로 줄여 쓴다. 상수 이름과 같은 METHOD_NOT_ALLOWED, UNSUPPORTED_MEDIA_TYPE 만
 *         enum 상수와 구별하려고 HttpStatus. 를 붙인다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.28
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.28        iwlee               최초 생성
 * 2026.12.01        iwlee               메시지 key 를 상수마다 직접 지정 (예: error.post.missing), HttpStatus static import
 * </pre>
 */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {

	INVALID_INPUT(BAD_REQUEST, "error.invalid.input"),
	RESOURCE_NOT_FOUND(NOT_FOUND, "error.resource.missing"),
	METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "error.method.unsupported"),
	DATA_CONFLICT(CONFLICT, "error.data.conflict"),
	INTERNAL_ERROR(INTERNAL_SERVER_ERROR, "error.server.internal"),

	POST_NOT_FOUND(NOT_FOUND, "error.post.missing"),
	COMMENT_NOT_FOUND(NOT_FOUND, "error.comment.missing"),
	POST_HAS_COMMENTS(CONFLICT, "error.post.commented"),
	COMMENT_HAS_REPLIES(CONFLICT, "error.comment.replied"),
	/** {0}: 최대 댓글 단계 */
	COMMENT_DEPTH_EXCEEDED(BAD_REQUEST, "error.comment.depth"),
	PARENT_COMMENT_MISMATCH(BAD_REQUEST, "error.comment.parent"),
	/** 일반 사용자가 답글이 달린 원글을 삭제하려는 경우 (관리자는 답글과 함께 삭제한다) */
	POST_HAS_REPLY_POSTS(CONFLICT, "error.post.replied"),
	/** 답글에 답글을 달려는 경우 (답글은 한 단계뿐이다. 답글에 대한 의견은 댓글로 단다) */
	REPLY_TO_REPLY_NOT_ALLOWED(BAD_REQUEST, "error.reply.nested"),
	/** 답글을 붙박이글로 등록·지정하려는 경우 */
	REPLY_PINNED_NOT_ALLOWED(BAD_REQUEST, "error.reply.pinned"),
	/** 붙박이글(공지)에 답글을 달려는 경우 (관리자도 안 된다) */
	REPLY_TO_PINNED_NOT_ALLOWED(BAD_REQUEST, "error.pinned.reply"),
	/** 답글이 달린 게시글을 붙박이글로 바꾸려는 경우 (붙박이글에는 답글이 없어야 한다) */
	PINNED_POST_HAS_REPLIES(CONFLICT, "error.pinned.replied"),
	/** 다른 사람의 비밀글을 비밀번호 없이 보려는 경우 (화면은 비밀번호 입력 화면으로 간다) */
	SECRET_POST_LOCKED(FORBIDDEN, "error.secret.locked"),
	/** 비밀글 비밀번호가 맞지 않는 경우 */
	SECRET_PASSWORD_MISMATCH(FORBIDDEN, "error.secret.mismatch"),
	/** 비밀글로 등록·변경하면서 비밀번호(숫자 네 자리)를 넣지 않은 경우 */
	SECRET_PASSWORD_REQUIRED(BAD_REQUEST, "error.secret.required"),
	/** 다른 사용자의 게시글/댓글을 수정·삭제하려는 경우 */
	NOT_OWNER(FORBIDDEN, "error.owner.only"),
	/** {0}: 붙박이글 최대 건수 */
	PINNED_LIMIT_EXCEEDED(CONFLICT, "error.pinned.limit"),
	/** 관리자(USER_ROLE = ADMIN)만 쓸 수 있는 기능 (엑셀 업로드, 붙박이글 등록 등) */
	ADMIN_ONLY(FORBIDDEN, "error.admin.only"),

	UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "error.media.unsupported"),
	/** {0}: 파일 1개당 최대 크기 (예: 10MB) */
	FILE_SIZE_EXCEEDED(PAYLOAD_TOO_LARGE, "error.file.size"),
	FILE_NOT_FOUND(NOT_FOUND, "error.file.missing"),
	FILE_STORE_FAILED(INTERNAL_SERVER_ERROR, "error.file.store"),
	/** {0}: 엑셀 다운로드 최대 행 수, {1}: 다운로드하려는 행 수 */
	EXCEL_ROW_LIMIT_EXCEEDED(BAD_REQUEST, "error.download.limit"),
	/** 확장자가 .xlsx 가 아니거나 xlsx 로 읽을 수 없는 파일 (구형 .xls, 암호 설정, 손상 등) */
	EXCEL_INVALID_FILE(BAD_REQUEST, "error.excel.file"),
	/** {0}: 첫 행(헤더)에 없는 열 이름 목록 (업로드 양식과 다름) */
	EXCEL_INVALID_HEADER(BAD_REQUEST, "error.excel.header"),
	/** 헤더 아래에 데이터 행이 없음 */
	EXCEL_NO_DATA(BAD_REQUEST, "error.excel.empty"),
	/** {0}: 엑셀 업로드 최대 행 수, {1}: 업로드한 데이터 행 수 */
	EXCEL_UPLOAD_ROW_LIMIT_EXCEEDED(BAD_REQUEST, "error.upload.limit"),
	/** {0}: 오류 건수. 행별 오류는 응답 errors[] (row, field, message) 에 담는다. (ExcelValidationException) */
	EXCEL_VALIDATION_FAILED(BAD_REQUEST, "error.excel.invalid"),

	/** 세션 쿠키 없이 로그인이 필요한 API 를 호출한 경우 */
	LOGIN_REQUIRED(UNAUTHORIZED, "error.login.required"),
	/** 세션 쿠키는 있으나 서버에 그 세션이 없는 경우 (타임아웃, 서버 재기동 등) */
	SESSION_EXPIRED(UNAUTHORIZED, "error.session.expired"),
	/** 로그인 ID 가 없거나 비밀번호가 틀린 경우 (어느 쪽인지 알려 주지 않는다) */
	LOGIN_FAILED(UNAUTHORIZED, "error.login.failed"),
	/** 잠김(LOCKED) / 탈퇴(WITHDRAWN) 계정 */
	ACCOUNT_UNAVAILABLE(FORBIDDEN, "error.account.unavailable"),

	/** 회원 정보 조회 : 없는 사용자 ID */
	USER_NOT_FOUND(NOT_FOUND, "error.user.missing"),
	/** 회원 가입 : 비밀번호 확인이 비밀번호와 다름 */
	PASSWORD_CONFIRM_MISMATCH(BAD_REQUEST, "error.password.confirm"),
	/** 회원 가입 : 이미 사용 중인 사용자 ID = 로그인 ID (대소문자 구분 없음) */
	USER_ID_DUPLICATED(CONFLICT, "error.id.duplicated"),
	/** 회원 가입 : 이미 사용 중인 사용자 이름 */
	USER_NAME_DUPLICATED(CONFLICT, "error.name.duplicated"),
	/** 회원 가입 : 이미 사용 중인 이메일 */
	EMAIL_DUPLICATED(CONFLICT, "error.email.duplicated"),
	/** 회원 가입 : 관리자(USER_ROLE = ADMIN)로는 가입할 수 없음 */
	SIGNUP_ADMIN_NOT_ALLOWED(FORBIDDEN, "error.signup.admin"),
	/** 개인정보 수정 : 새 비밀번호를 정할 때 현재 비밀번호를 입력하지 않았거나 틀림 */
	CURRENT_PASSWORD_MISMATCH(BAD_REQUEST, "error.password.current"),

	/** 주소 검색어가 '도로명 + 건물번호' / '동·리 + 지번' 형식이 아님 */
	ADDRESS_KEYWORD_INVALID(BAD_REQUEST, "error.address.keyword"),
	/** 회원 가입 : 고른 주소(도로명주소관리번호)가 TB_ZIPCODE 에 없음 (주소 DB 를 다시 적재한 경우 등) */
	ADDRESS_NOT_FOUND(BAD_REQUEST, "error.address.missing"),

	/** 회원 사진 : 확장자가 .png / .jpg / .jpeg 가 아니거나, 내용이 PNG·JPEG 이미지가 아니거나, 빈 파일 */
	PHOTO_INVALID_TYPE(BAD_REQUEST, "error.photo.type"),
	/** {0}: 회원 사진 최대 크기 (board.user.photo.max-size, 예: 10MB) */
	PHOTO_SIZE_EXCEEDED(PAYLOAD_TOO_LARGE, "error.photo.size"),

	/** [어드민] 자동 로그인 세션은 관리자 기능을 쓸 수 없음 (관리자 로그인으로 비밀번호를 다시 확인해야 함) */
	ADMIN_REAUTH_REQUIRED(FORBIDDEN, "error.admin.relogin"),
	/** [어드민] 사용자 관리 : 관리자 자신의 권한·상태 변경 */
	ADMIN_SELF_CHANGE_NOT_ALLOWED(BAD_REQUEST, "error.admin.self"),
	/** [어드민] 사용자 관리 : 잠긴(LOCKED) 사용자가 아니어서 잠금 해제할 수 없음 */
	USER_NOT_LOCKED(CONFLICT, "error.user.unlocked");

	private final HttpStatus status;

	/** 메시지소스 key (예: error.post.missing) */
	private final String messageKey;
}
