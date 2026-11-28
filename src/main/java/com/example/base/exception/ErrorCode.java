package com.example.base.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * ErrorCode.java
 * @Description
 * <pre>
 *     업무 오류 코드 정의
 *       - 오류 메시지는 메시지소스(message/messages*.properties)의 "error.{코드명}" 키로 관리한다.
 *         예: POST_NOT_FOUND → error.POST_NOT_FOUND
 * </pre>
 * @Author iwlee
 * @Since 2026.11.02
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.02        iwlee               최초 생성
 * 2026.11.07        iwlee               첨부 파일 오류 코드 추가
 * 2026.11.08        iwlee               오류 메시지를 메시지소스로 이관 (다국어)
 * 2026.11.10        iwlee               붙박이글 최대 건수 초과 오류 코드 추가
 * 2026.11.10        iwlee               엑셀 다운로드 최대 행 수 초과 오류 코드 추가
 * 2026.11.11        iwlee               관리자 전용 기능, 엑셀 업로드 오류 코드 추가
 * 2026.11.12        iwlee               회원 가입 / 회원 정보 조회 오류 코드 추가
 * 2026.11.12        iwlee               도로명주소 검색 오류 코드 추가
 * 2026.11.12        iwlee               사용자 ID 를 로그인 ID(문자열)로 변경 (일련번호 USER_ID 제거)
 * 2026.11.25        iwlee               어드민 사용자 관리 오류 코드 추가
 * 2026.11.25        iwlee               자동 로그인 세션의 관리자 재인증 오류 코드 추가
 * 2026.11.25        iwlee               개인정보 수정 현재 비밀번호 불일치 오류 코드 추가
 * 2026.11.25        iwlee               사용자 삭제 제거에 따라 USER_HAS_DATA 삭제
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * 2026.11.26        iwlee               회원 사진 오류 코드(PHOTO_INVALID_TYPE, PHOTO_SIZE_EXCEEDED) 추가
 * 2026.11.26        iwlee               답글 오류 코드 추가 (POST_HAS_REPLY_POSTS, REPLY_TO_REPLY_NOT_ALLOWED 등)
 * 2026.11.26        iwlee               붙박이글 답글 오류 코드 추가 (REPLY_TO_PINNED_NOT_ALLOWED, PINNED_POST_HAS_REPLIES)
 * 2026.11.26        iwlee               비밀글 오류 코드 추가 (SECRET_POST_LOCKED, SECRET_PASSWORD_MISMATCH 등)
 * </pre>
 */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {

	INVALID_INPUT(HttpStatus.BAD_REQUEST),
	RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND),
	METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED),
	DATA_CONFLICT(HttpStatus.CONFLICT),
	INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR),

	POST_NOT_FOUND(HttpStatus.NOT_FOUND),
	COMMENT_NOT_FOUND(HttpStatus.NOT_FOUND),
	POST_HAS_COMMENTS(HttpStatus.CONFLICT),
	COMMENT_HAS_REPLIES(HttpStatus.CONFLICT),
	/** {0}: 최대 댓글 단계 */
	COMMENT_DEPTH_EXCEEDED(HttpStatus.BAD_REQUEST),
	PARENT_COMMENT_MISMATCH(HttpStatus.BAD_REQUEST),
	/** 일반 사용자가 답글이 달린 원글을 삭제하려는 경우 (관리자는 답글과 함께 삭제한다) */
	POST_HAS_REPLY_POSTS(HttpStatus.CONFLICT),
	/** 답글에 답글을 달려는 경우 (답글은 한 단계뿐이다. 답글에 대한 의견은 댓글로 단다) */
	REPLY_TO_REPLY_NOT_ALLOWED(HttpStatus.BAD_REQUEST),
	/** 답글을 붙박이글로 등록·지정하려는 경우 */
	REPLY_PINNED_NOT_ALLOWED(HttpStatus.BAD_REQUEST),
	/** 붙박이글(공지)에 답글을 달려는 경우 (관리자도 안 된다) */
	REPLY_TO_PINNED_NOT_ALLOWED(HttpStatus.BAD_REQUEST),
	/** 답글이 달린 게시글을 붙박이글로 바꾸려는 경우 (붙박이글에는 답글이 없어야 한다) */
	PINNED_POST_HAS_REPLIES(HttpStatus.CONFLICT),
	/** 다른 사람의 비밀글을 비밀번호 없이 보려는 경우 (화면은 비밀번호 입력 화면으로 간다) */
	SECRET_POST_LOCKED(HttpStatus.FORBIDDEN),
	/** 비밀글 비밀번호가 맞지 않는 경우 */
	SECRET_PASSWORD_MISMATCH(HttpStatus.FORBIDDEN),
	/** 비밀글로 등록·변경하면서 비밀번호(숫자 네 자리)를 넣지 않은 경우 */
	SECRET_PASSWORD_REQUIRED(HttpStatus.BAD_REQUEST),
	/** 다른 사용자의 게시글/댓글을 수정·삭제하려는 경우 */
	NOT_OWNER(HttpStatus.FORBIDDEN),
	/** {0}: 붙박이글 최대 건수 */
	PINNED_LIMIT_EXCEEDED(HttpStatus.CONFLICT),
	/** 관리자(USER_ROLE = ADMIN)만 쓸 수 있는 기능 (엑셀 업로드, 붙박이글 등록 등) */
	ADMIN_ONLY(HttpStatus.FORBIDDEN),

	UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE),
	/** {0}: 파일 1개당 최대 크기 (예: 10MB) */
	FILE_SIZE_EXCEEDED(HttpStatus.PAYLOAD_TOO_LARGE),
	FILE_NOT_FOUND(HttpStatus.NOT_FOUND),
	FILE_STORE_FAILED(HttpStatus.INTERNAL_SERVER_ERROR),
	/** {0}: 엑셀 다운로드 최대 행 수, {1}: 다운로드하려는 행 수 */
	EXCEL_ROW_LIMIT_EXCEEDED(HttpStatus.BAD_REQUEST),
	/** 확장자가 .xlsx 가 아니거나 xlsx 로 읽을 수 없는 파일 (구형 .xls, 암호 설정, 손상 등) */
	EXCEL_INVALID_FILE(HttpStatus.BAD_REQUEST),
	/** {0}: 첫 행(헤더)에 없는 열 이름 목록 (업로드 양식과 다름) */
	EXCEL_INVALID_HEADER(HttpStatus.BAD_REQUEST),
	/** 헤더 아래에 데이터 행이 없음 */
	EXCEL_NO_DATA(HttpStatus.BAD_REQUEST),
	/** {0}: 엑셀 업로드 최대 행 수, {1}: 업로드한 데이터 행 수 */
	EXCEL_UPLOAD_ROW_LIMIT_EXCEEDED(HttpStatus.BAD_REQUEST),
	/** {0}: 오류 건수. 행별 오류는 응답 errors[] (row, field, message) 에 담는다. (ExcelValidationException) */
	EXCEL_VALIDATION_FAILED(HttpStatus.BAD_REQUEST),

	/** 세션 쿠키 없이 로그인이 필요한 API 를 호출한 경우 */
	LOGIN_REQUIRED(HttpStatus.UNAUTHORIZED),
	/** 세션 쿠키는 있으나 서버에 그 세션이 없는 경우 (타임아웃, 서버 재기동 등) */
	SESSION_EXPIRED(HttpStatus.UNAUTHORIZED),
	/** 로그인 ID 가 없거나 비밀번호가 틀린 경우 (어느 쪽인지 알려 주지 않는다) */
	LOGIN_FAILED(HttpStatus.UNAUTHORIZED),
	/** 잠김(LOCKED) / 탈퇴(WITHDRAWN) 계정 */
	ACCOUNT_UNAVAILABLE(HttpStatus.FORBIDDEN),

	/** 회원 정보 조회 : 없는 사용자 ID */
	USER_NOT_FOUND(HttpStatus.NOT_FOUND),
	/** 회원 가입 : 비밀번호 확인이 비밀번호와 다름 */
	PASSWORD_CONFIRM_MISMATCH(HttpStatus.BAD_REQUEST),
	/** 회원 가입 : 이미 사용 중인 사용자 ID = 로그인 ID (대소문자 구분 없음) */
	USER_ID_DUPLICATED(HttpStatus.CONFLICT),
	/** 회원 가입 : 이미 사용 중인 사용자 이름 */
	USER_NAME_DUPLICATED(HttpStatus.CONFLICT),
	/** 회원 가입 : 이미 사용 중인 이메일 */
	EMAIL_DUPLICATED(HttpStatus.CONFLICT),
	/** 회원 가입 : 관리자(USER_ROLE = ADMIN)로는 가입할 수 없음 */
	SIGNUP_ADMIN_NOT_ALLOWED(HttpStatus.FORBIDDEN),
	/** 개인정보 수정 : 새 비밀번호를 정할 때 현재 비밀번호를 입력하지 않았거나 틀림 */
	CURRENT_PASSWORD_MISMATCH(HttpStatus.BAD_REQUEST),

	/** 주소 검색어가 '도로명 + 건물번호' / '동·리 + 지번' 형식이 아님 */
	ADDRESS_KEYWORD_INVALID(HttpStatus.BAD_REQUEST),
	/** 회원 가입 : 고른 주소(도로명주소관리번호)가 TB_ZIPCODE 에 없음 (주소 DB 를 다시 적재한 경우 등) */
	ADDRESS_NOT_FOUND(HttpStatus.BAD_REQUEST),

	/** 회원 사진 : 확장자가 .png / .jpg / .jpeg 가 아니거나, 내용이 PNG·JPEG 이미지가 아니거나, 빈 파일 */
	PHOTO_INVALID_TYPE(HttpStatus.BAD_REQUEST),
	/** {0}: 회원 사진 최대 크기 (board.user.photo.max-size, 예: 10MB) */
	PHOTO_SIZE_EXCEEDED(HttpStatus.PAYLOAD_TOO_LARGE),

	/** [어드민] 자동 로그인 세션은 관리자 기능을 쓸 수 없음 (관리자 로그인으로 비밀번호를 다시 확인해야 함) */
	ADMIN_REAUTH_REQUIRED(HttpStatus.FORBIDDEN),
	/** [어드민] 사용자 관리 : 관리자 자신의 권한·상태 변경 */
	ADMIN_SELF_CHANGE_NOT_ALLOWED(HttpStatus.BAD_REQUEST),
	/** [어드민] 사용자 관리 : 잠긴(LOCKED) 사용자가 아니어서 잠금 해제할 수 없음 */
	USER_NOT_LOCKED(HttpStatus.CONFLICT);

	private static final String MESSAGE_KEY_PREFIX = "error.";

	private final HttpStatus status;

	/**
	 * 이 오류 코드의 메시지소스 키를 만든다.
	 * @return 메시지 키 (예: error.POST_NOT_FOUND)
	 */
	public String getMessageKey() {
		return MESSAGE_KEY_PREFIX + name();
	}
}
