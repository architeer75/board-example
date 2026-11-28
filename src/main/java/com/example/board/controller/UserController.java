package com.example.board.controller;

import java.time.Duration;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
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
import com.example.base.domain.UserSessionVo;
import com.example.board.domain.MyInfoUpdateVo;
import com.example.board.domain.UserSignupVo;
import com.example.board.domain.UserVo;
import com.example.board.service.UserPhotoSupport;
import com.example.board.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * UserController.java
 * @Description
 * <pre>
 *     회원 컨트롤러 (회원 가입, 회원 정보 조회, 개인정보 수정, 회원 사진)
 *       - 회원 가입은 로그인 없이 호출한다. (SecurityConfig.PUBLIC_API)
 *         가입 요청이 오면 기존 로그인 세션이 있더라도 먼저 없앤다. 가입 후에는 로그인 화면에서 다시 로그인한다.
 *       - 회원 정보 조회는 로그인 세션이 필요하다.
 *       - 개인정보 수정(/me)은 로그인 세션의 본인 정보만 바꾼다. 경로에 사용자 ID 를 받지 않으므로 다른 사람의 정보는 바꿀 수 없다.
 *       - 회원 사진(TB_BOARD_USER.PHOTO, MEDIUMBLOB) : 가입할 때 함께 올리거나(multipart) 나중에 /me/photo 로 바꾼다.
 *         사진은 회원 정보 JSON 에 넣지 않고 이미지 주소(/users/{userId}/photo)로 따로 내려준다.
 *         화면은 {@code <img src>} 로 바로 보여 주고, 브라우저가 캐시한다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.12
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.12        iwlee               최초 생성
 * 2026.11.12        iwlee               사용자 ID 를 로그인 ID(문자열)로 변경 (일련번호 USER_ID 제거)
 * 2026.11.25        iwlee               개인정보 수정(PUT /me : 이메일, 주소, 비밀번호) 추가
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * 2026.11.26        iwlee               회원 사진 추가 (사진과 함께 가입, 사진 조회, 내 사진 변경·기본 사진으로 되돌리기)
 * </pre>
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/user/v1")
@Tag(name = "User Controller",
	description = "회원 가입, 회원 정보 조회, 개인정보 수정, 회원 사진 컨트롤러다. 회원 가입은 로그인 없이 호출한다.")
public class UserController {

	/** 사진 캐시 유지 시간. 화면은 사진 주소에 사진 버전(?v=)을 붙이므로 사진이 바뀌면 주소가 달라져 새로 받는다. */
	private static final Duration PHOTO_CACHE = Duration.ofDays(1);

	private final UserService userService;

	/**
	 * multipart 회원 가입의 폼 필드는 가입 입력 항목만 바인딩한다.
	 * 파트 photo 가 UserSignupVo.photo(byte[], 서버가 채우는 값)에 바로 묶이지 않도록 막는다.
	 * @param binder "signup" 파라미터 바인더
	 */
	@InitBinder("signup")
	public void initSignupBinder(WebDataBinder binder) {
		binder.setAllowedFields("userId", "password", "passwordConfirm", "userName", "email", "roadAddrMgtNo",
			"addressDetail", "userRole");
	}

	/**
	 * 회원 가입을 처리한다. 남아 있는 로그인 세션은 먼저 없애고 일반 사용자(USER, ACTIVE)로 등록한다.
	 * 사진은 기본 사진(사람 실루엣)을 넣는다.
	 * @param signup 가입 정보 (사용자 ID, 비밀번호, 사용자 이름, 이메일, 주소)
	 * @param request 요청 (남아 있는 세션을 없앤다)
	 * @return 가입한 회원 정보
	 */
	@PostMapping(value = "/signup", consumes = MediaType.APPLICATION_JSON_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "02-01. 회원 가입",
		description = "사용자 ID(= 로그인 ID), 비밀번호, 사용자 이름, 이메일, 주소(03-01 의 roadAddrMgtNo + 상세 주소)를 검증해 "
			+ "일반 사용자(USER, ACTIVE)로 등록한다. 바로 로그인할 수 있다. "
			+ "사진은 기본 사진(사람 실루엣)을 넣는다. (사진을 함께 올리려면 02-01-01) "
			+ "로그인 세션이 있으면 먼저 없앤다. 입력값 오류 400 INVALID_INPUT, "
			+ "비밀번호 확인 불일치 400 PASSWORD_CONFIRM_MISMATCH, ADMIN 가입 시도 403 SIGNUP_ADMIN_NOT_ALLOWED, "
			+ "없는 주소 400 ADDRESS_NOT_FOUND, 중복 409 USER_ID_DUPLICATED / USER_NAME_DUPLICATED / EMAIL_DUPLICATED")
	public ApiResponse<UserVo> signup(@RequestBody @Valid UserSignupVo signup, HttpServletRequest request) {
		clearSession(request);
		return ApiResponse.ok(userService.signup(signup, null));
	}

	/**
	 * 사진과 함께 회원 가입을 처리한다. (multipart/form-data) 사진을 빼면 기본 사진을 넣는다.
	 * @param signup 가입 정보 (폼 필드 userId, password, passwordConfirm, userName, email, roadAddrMgtNo, addressDetail)
	 * @param photo 사진 파일 (PNG, JPG, 없으면 null)
	 * @param request 요청 (남아 있는 세션을 없앤다)
	 * @return 가입한 회원 정보
	 */
	@PostMapping(value = "/signup", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "02-01-01. 회원 가입 (사진)",
		description = "multipart/form-data 로 02-01 의 가입 항목(폼 필드)과 사진(photo 파트, 선택)을 함께 보낸다. "
			+ "사진은 PNG·JPG 만 되고(400 PHOTO_INVALID_TYPE) board.user.photo.max-size(기본 10MB)를 넘으면 "
			+ "413 PHOTO_SIZE_EXCEEDED. photo 파트를 빼면 기본 사진(사람 실루엣)을 넣는다. 그 밖의 오류는 02-01 과 같다.")
	public ApiResponse<UserVo> signupWithPhoto(@ModelAttribute("signup") @Valid UserSignupVo signup,
		@RequestPart(value = "photo", required = false) MultipartFile photo, HttpServletRequest request) {
		clearSession(request);
		return ApiResponse.ok(userService.signup(signup, photo));
	}

	/** 가입 요청이 오면 남아 있는 로그인 세션을 없앤다. (가입 후에는 로그인 화면에서 다시 로그인한다) */
	private static void clearSession(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session != null) {
			session.invalidate();
		}
		SecurityContextHolder.clearContext();
	}

	/**
	 * 회원의 공개 정보를 조회한다. 주소는 본인·관리자에게만 모두 보여 주고 다른 사용자에게는 시도·시군구까지만 보여 준다.
	 * @param userId 사용자 ID
	 * @return 회원 정보
	 */
	@GetMapping("/users/{userId}")
	@Operation(summary = "02-02. 회원 정보 조회",
		description = "회원의 공개 정보(사용자 이름, 이메일, 주소, 권한, 상태, 가입일시)를 조회한다. "
			+ "주소는 본인·관리자에게만 모두 보여 주고 다른 사용자에게는 시도·시군구까지만 보여 준다. 없으면 404 USER_NOT_FOUND")
	public ApiResponse<UserVo> getUser(@PathVariable String userId) {
		return ApiResponse.ok(userService.getUser(userId));
	}

	/**
	 * 로그인한 본인의 이메일·주소·비밀번호를 바꾼다. 바뀐 이메일은 로그인 세션에도 반영한다.
	 * @param myInfo 바꿀 정보 (비밀번호를 비우면 바꾸지 않는다)
	 * @param userSession 로그인 사용자
	 * @param request 요청 (세션에 바뀐 사용자 정보를 다시 넣는다)
	 * @return 바뀐 회원 정보
	 */
	@PutMapping("/me")
	@Operation(summary = "02-03. 개인정보 수정",
		description = "로그인한 본인의 이메일, 주소, 비밀번호를 바꾼다. 주소는 새로 고른 경우에만 roadAddrMgtNo 를 보내고 "
			+ "생략하면 상세 주소만 바꾼다. 비밀번호는 password 를 비우면 바꾸지 않고, 바꿀 때는 passwordConfirm 과 "
			+ "currentPassword 가 필요하다. 바꾸면 모든 자동 로그인 토큰을 폐기한다(지금 세션은 유지). "
			+ "입력값 오류 400 INVALID_INPUT, 비밀번호 확인 불일치 400 PASSWORD_CONFIRM_MISMATCH, "
			+ "현재 비밀번호 불일치 400 CURRENT_PASSWORD_MISMATCH, 없는 주소 400 ADDRESS_NOT_FOUND, "
			+ "다른 사용자의 이메일 409 EMAIL_DUPLICATED")
	public ApiResponse<UserVo> updateMyInfo(@RequestBody @Valid MyInfoUpdateVo myInfo,
		@Parameter(hidden = true) @AuthenticationPrincipal UserSessionVo userSession, HttpServletRequest request) {
		UserVo user = userService.updateMyInfo(userSession.getUserId(), myInfo);

		// 로그인 세션의 이메일도 바꾼다. 같은 객체라도 세션에 다시 넣어야 세션 저장소(복제·외부 저장소)에 반영된다.
		userSession.setEmail(user.getEmail());
		HttpSession session = request.getSession(false);
		if (session != null) {
			session.setAttribute(UserSessionVo.SESSION_KEY, userSession);
		}
		return ApiResponse.ok(user);
	}

	/**
	 * 회원 사진을 이미지로 내려준다. 로그인한 사용자는 다른 회원의 사진도 볼 수 있다.
	 * @param userId 사용자 ID
	 * @return 사진 (Content-Type 은 내용으로 정한 image/png 또는 image/jpeg)
	 */
	@GetMapping("/users/{userId}/photo")
	@Operation(summary = "02-04. 회원 사진 조회",
		description = "사진을 이미지(image/png, image/jpeg)로 내려준다. 화면은 <img src> 로 쓰고 주소에 사진 버전(?v=photoVersion)을 "
			+ "붙인다. 브라우저 캐시 1일(private). 없는 사용자 404 USER_NOT_FOUND")
	public ResponseEntity<byte[]> getPhoto(@PathVariable String userId) {
		byte[] photo = userService.getPhoto(userId);
		MediaType mediaType = UserPhotoSupport.mediaTypeOf(photo);
		return ResponseEntity.ok()
			.contentType(mediaType == null ? MediaType.APPLICATION_OCTET_STREAM : mediaType)
			.contentLength(photo.length)
			// 로그인한 사용자만 보는 개인정보이므로 공유 캐시(프록시)에는 남기지 않는다.
			.cacheControl(CacheControl.maxAge(PHOTO_CACHE).cachePrivate())
			.body(photo);
	}

	/**
	 * 로그인한 본인의 사진을 올린 파일로 바꾼다. (multipart/form-data, 파트 photo)
	 * @param photo 사진 파일 (PNG, JPG)
	 * @param userSession 로그인 사용자
	 * @return 바뀐 회원 정보 (사진 버전이 바뀐다)
	 */
	@PutMapping(value = "/me/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@Operation(summary = "02-05. 내 사진 변경",
		description = "multipart/form-data 의 photo 파트로 로그인한 본인의 사진을 바꾼다. PNG·JPG 가 아니면 "
			+ "400 PHOTO_INVALID_TYPE, board.user.photo.max-size(기본 10MB) 초과 413 PHOTO_SIZE_EXCEEDED, "
			+ "photo 파트가 없으면 400 INVALID_INPUT")
	public ApiResponse<UserVo> changeMyPhoto(@RequestPart("photo") MultipartFile photo,
		@Parameter(hidden = true) @AuthenticationPrincipal UserSessionVo userSession) {
		return ApiResponse.ok(userService.changePhoto(userSession.getUserId(), photo));
	}

	/**
	 * 로그인한 본인의 사진을 기본 사진(사람 실루엣)으로 되돌린다.
	 * @param userSession 로그인 사용자
	 * @return 바뀐 회원 정보 (사진 버전이 바뀐다)
	 */
	@DeleteMapping("/me/photo")
	@Operation(summary = "02-06. 내 사진을 기본 사진으로",
		description = "사진을 기본 사진(사람 실루엣)으로 되돌린다. PHOTO 는 NOT NULL 이므로 지우지 않고 기본 사진을 넣는다.")
	public ApiResponse<UserVo> resetMyPhoto(
		@Parameter(hidden = true) @AuthenticationPrincipal UserSessionVo userSession) {
		return ApiResponse.ok(userService.resetPhoto(userSession.getUserId()));
	}
}
