package com.example.board.service;

import org.springframework.web.multipart.MultipartFile;

import com.example.base.domain.PagingVo;
import com.example.board.domain.AdminSearchVo;
import com.example.board.domain.AdminUpdateVo;
import com.example.board.domain.AdminVo;

/**
 * AdminService.java
 * @Description
 * <pre>
 *     [어드민] 사용자 관리 서비스 (관리자 권한은 AdminInterceptor 가 검사한다)
 * </pre>
 * @Author iwlee
 * @Since 2026.11.25
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.25        iwlee               최초 생성
 * 2026.11.25        iwlee               사용자 삭제 제거 (탈퇴 상태로 로그인을 막는다)
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * 2026.11.26        iwlee               사용자 사진 변경·기본 사진으로 되돌리기 추가
 * </pre>
 */
public interface AdminService {

	/**
	 * [어드민] 검색 조건·정렬·페이지로 사용자 목록을 조회한다.
	 * @param searchVo 검색 조건
	 * @return 사용자 목록 한 페이지
	 */
	PagingVo<AdminVo> getUsers(AdminSearchVo searchVo);

	/**
	 * [어드민] 사용자 상세 정보를 조회한다. 없으면 404 USER_NOT_FOUND
	 * @param userId 사용자 ID
	 * @return 사용자 상세 정보
	 */
	AdminVo getUser(String userId);

	/**
	 * [어드민] 사용자의 권한·상태를 바꾼다. 자기 자신은 400 ADMIN_SELF_CHANGE_NOT_ALLOWED
	 * 정상이 아니던 계정을 정상(ACTIVE)으로 바꾸면 로그인 실패 횟수도 0 으로 돌린다.
	 * @param userId 사용자 ID
	 * @param update 바꿀 권한·상태
	 * @return 바뀐 사용자 정보
	 */
	AdminVo updateUser(String userId, AdminUpdateVo update);

	/**
	 * [어드민] 잠긴 사용자의 잠금을 해제한다. 잠긴 사용자가 아니면 409 USER_NOT_LOCKED
	 * @param userId 사용자 ID
	 * @return 바뀐 사용자 정보
	 */
	AdminVo unlockUser(String userId);

	/**
	 * [어드민] 사용자의 사진을 올린 파일로 바꾼다. 자기 자신의 사진도 바꿀 수 있다.
	 * 없으면 404 USER_NOT_FOUND, PNG·JPG 가 아니면 400 PHOTO_INVALID_TYPE, 크기 초과는 413 PHOTO_SIZE_EXCEEDED
	 * @param userId 사용자 ID
	 * @param photo 사진 파일
	 * @return 바뀐 사용자 정보 (사진 버전이 바뀐다)
	 */
	AdminVo changeUserPhoto(String userId, MultipartFile photo);

	/**
	 * [어드민] 사용자의 사진을 기본 사진(사람 실루엣)으로 되돌린다. 없으면 404 USER_NOT_FOUND
	 * @param userId 사용자 ID
	 * @return 바뀐 사용자 정보 (사진 버전이 바뀐다)
	 */
	AdminVo resetUserPhoto(String userId);
}
