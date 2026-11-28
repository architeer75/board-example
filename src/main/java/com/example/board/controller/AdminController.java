package com.example.board.controller;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.example.base.domain.ApiResponse;
import com.example.base.domain.PagingVo;
import com.example.board.domain.AdminSearchVo;
import com.example.board.domain.AdminUpdateVo;
import com.example.board.domain.AdminVo;
import com.example.board.service.AdminService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * AdminController.java
 * @Description
 * <pre>
 *     [어드민] 사용자 관리 컨트롤러 (TB_BOARD_USER)
 *       - /api/admin/** 는 관리자(USER_ROLE = ADMIN)만 호출할 수 있다. (AdminInterceptor, 아니면 403 ADMIN_ONLY)
 *       - 사진 보기는 회원 API(GET /api/user/v1/users/{userId}/photo)를 같이 쓰고, 바꾸기·되돌리기만 여기에 둔다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.25
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.25        iwlee               최초 생성
 * 2026.11.25        iwlee               사용자 삭제 API 제거 (탈퇴 상태로 로그인을 막는다)
 * 2026.11.25        iwlee               사용자 목록 검색 조건을 아이디·사용자 이름·이메일 개별 조건으로 변경
 * 2026.11.25        iwlee               사용자 목록 정렬(sort/order) 추가
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * 2026.11.26        iwlee               사용자 사진 변경(PUT)·기본 사진으로 되돌리기(DELETE) 추가
 * </pre>
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/v1")
@Tag(name = "Admin Controller", description = "[어드민] 사용자 관리 컨트롤러다. 관리자만 호출할 수 있다. (403 ADMIN_ONLY)")
public class AdminController {

	private final AdminService adminService;

	/**
	 * [어드민] 검색 조건·정렬·페이지로 사용자 목록을 조회한다.
	 * @param searchVo 검색 조건 (아이디·이름·이메일 부분 일치, 권한·상태, 정렬, 페이지)
	 * @return 사용자 목록 한 페이지
	 */
	@GetMapping("/users")
	@Operation(summary = "04-01. 사용자 목록 조회",
		description = "아이디(userId), 사용자 이름(userName), 이메일(email)은 각각 부분 일치, 권한(userRole), 상태(userStatus)는 "
			+ "일치 조건이며 넣은 조건을 모두 만족하는 사용자를 찾는다. 정렬은 sort / order (기본 가입일 내림차순)")
	public ApiResponse<PagingVo<AdminVo>> getUsers(@Valid AdminSearchVo searchVo) {
		return ApiResponse.ok(adminService.getUsers(searchVo));
	}

	/**
	 * [어드민] 사용자 상세 정보를 조회한다. 없으면 404 USER_NOT_FOUND
	 * @param userId 사용자 ID
	 * @return 사용자 상세 정보 (주소 전체, 로그인 실패 횟수, 게시글·댓글 수 포함)
	 */
	@GetMapping("/users/{userId}")
	@Operation(summary = "04-02. 사용자 상세 조회",
		description = "주소 전체, 로그인 실패 횟수, 마지막 로그인, 게시글·댓글 수를 포함해 조회한다. 없으면 404 USER_NOT_FOUND")
	public ApiResponse<AdminVo> getUser(@PathVariable String userId) {
		return ApiResponse.ok(adminService.getUser(userId));
	}

	/**
	 * [어드민] 사용자의 권한·상태를 바꾼다. 자기 자신은 400 ADMIN_SELF_CHANGE_NOT_ALLOWED
	 * @param userId 사용자 ID
	 * @param update 바꿀 권한·상태
	 * @return 바뀐 사용자 정보
	 */
	@PutMapping("/users/{userId}")
	@Operation(summary = "04-03. 사용자 권한·상태 변경",
		description = "권한(USER|ADMIN)과 상태(ACTIVE|LOCKED|WITHDRAWN)를 바꾼다. 정상(ACTIVE)으로 바꾸면 로그인 실패 횟수를 0 으로 돌린다. "
			+ "자기 자신은 400 ADMIN_SELF_CHANGE_NOT_ALLOWED. 바뀐 값은 대상 사용자가 다시 로그인할 때 반영된다.")
	public ApiResponse<AdminVo> updateUser(@PathVariable String userId,
		@RequestBody @Valid AdminUpdateVo update) {
		return ApiResponse.ok(adminService.updateUser(userId, update));
	}

	/**
	 * [어드민] 잠긴 사용자의 잠금을 해제한다. 잠긴 사용자가 아니면 409 USER_NOT_LOCKED
	 * @param userId 사용자 ID
	 * @return 바뀐 사용자 정보
	 */
	@PostMapping("/users/{userId}/unlock")
	@Operation(summary = "04-04. 사용자 잠금 해제",
		description = "잠긴(LOCKED) 사용자를 정상(ACTIVE)으로 바꾸고 로그인 실패 횟수를 0 으로 돌린다. "
			+ "잠긴 사용자가 아니면 409 USER_NOT_LOCKED")
	public ApiResponse<AdminVo> unlockUser(@PathVariable String userId) {
		return ApiResponse.ok(adminService.unlockUser(userId));
	}

	/**
	 * [어드민] 사용자의 사진을 올린 파일로 바꾼다. (multipart/form-data, 파트 photo)
	 * @param userId 사용자 ID
	 * @param photo 사진 파일 (PNG, JPG)
	 * @return 바뀐 사용자 정보 (사진 버전이 바뀐다)
	 */
	@PutMapping(value = "/users/{userId}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@Operation(summary = "04-05. 사용자 사진 변경",
		description = "multipart/form-data 의 photo 파트로 사진을 바꾼다. 사진은 02-04 로 받는다. "
			+ "PNG·JPG 가 아니면 400 PHOTO_INVALID_TYPE, 크기 초과(board.user.photo.max-size, 기본 10MB) 413 "
			+ "PHOTO_SIZE_EXCEEDED, photo 파트가 없으면 400 INVALID_INPUT, 없는 사용자 404 USER_NOT_FOUND")
	public ApiResponse<AdminVo> changeUserPhoto(@PathVariable String userId,
		@RequestPart("photo") MultipartFile photo) {
		return ApiResponse.ok(adminService.changeUserPhoto(userId, photo));
	}

	/**
	 * [어드민] 사용자의 사진을 기본 사진(사람 실루엣)으로 되돌린다.
	 * @param userId 사용자 ID
	 * @return 바뀐 사용자 정보 (사진 버전이 바뀐다)
	 */
	@DeleteMapping("/users/{userId}/photo")
	@Operation(summary = "04-06. 사용자 사진을 기본 사진으로",
		description = "사진을 기본 사진(사람 실루엣)으로 되돌린다. PHOTO 는 NOT NULL 이므로 지우지 않고 기본 사진을 넣는다. "
			+ "없는 사용자 404 USER_NOT_FOUND")
	public ApiResponse<AdminVo> resetUserPhoto(@PathVariable String userId) {
		return ApiResponse.ok(adminService.resetUserPhoto(userId));
	}
}
