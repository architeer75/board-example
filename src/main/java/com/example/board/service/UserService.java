package com.example.board.service;

import org.springframework.web.multipart.MultipartFile;

import com.example.board.domain.MyInfoUpdateVo;
import com.example.board.domain.UserSignupVo;
import com.example.board.domain.UserVo;

/**
 * UserService.java
 * @Description
 * <pre>
 *     회원 서비스 인터페이스 (회원 가입, 회원 정보 조회, 개인정보 수정, 회원 사진)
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
 * 2026.11.25        iwlee               개인정보 수정(이메일, 주소, 비밀번호) 추가
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * 2026.11.26        iwlee               회원 사진(가입 시 등록, 조회, 변경, 기본 사진으로 되돌리기) 추가
 * </pre>
 */
public interface UserService {

	/**
	 * 회원 가입 : 일반 사용자(USER), 정상(ACTIVE) 상태로 등록하므로 바로 로그인할 수 있다.
	 *   - 비밀번호 확인이 비밀번호와 다르면 400 PASSWORD_CONFIRM_MISMATCH
	 *   - 권한 ADMIN 으로는 가입할 수 없다. (403 SIGNUP_ADMIN_NOT_ALLOWED)
	 *   - 고른 주소(도로명주소관리번호)가 없으면 400 ADDRESS_NOT_FOUND
	 *   - 사용자 ID(= 로그인 ID) / 사용자 이름 / 이메일이 이미 있으면 409 (USER_ID_DUPLICATED / USER_NAME_DUPLICATED / EMAIL_DUPLICATED)
	 *   - 사진을 올리지 않으면 기본 사진(사람 실루엣)을 넣는다. 올린 사진이 PNG·JPG 가 아니면 400 PHOTO_INVALID_TYPE,
	 *     board.user.photo.max-size 를 넘으면 413 PHOTO_SIZE_EXCEEDED
	 * @param signup 가입 정보
	 * @param photo 사진 파일 (없으면 null)
	 * @return 가입한 회원 정보
	 */
	UserVo signup(UserSignupVo signup, MultipartFile photo);

	/**
	 * 회원 정보 조회. 없으면 404 USER_NOT_FOUND
	 * 주소는 본인과 관리자에게만 모두 보여 주고, 다른 사용자에게는 시도·시군구까지만 보여 준다. (addressMasked)
	 * @param userId 사용자 ID
	 * @return 회원 정보 (다른 사용자이면 주소를 가린다)
	 */
	UserVo getUser(String userId);

	/**
	 * 개인정보 수정 : 로그인한 본인(userId = 로그인 세션의 사용자 ID)의 이메일, 주소, 비밀번호를 바꾼다.
	 *   - 이메일을 다른 사용자가 쓰고 있으면 409 EMAIL_DUPLICATED (자기 이메일을 그대로 두면 통과)
	 *   - 새 주소를 고르지 않으면(roadAddrMgtNo 없음) 우편번호·기본 주소는 그대로 두고, 고른 주소가 없으면 400 ADDRESS_NOT_FOUND
	 *   - 새 비밀번호를 정하면 비밀번호 확인과 같아야 하고(400 PASSWORD_CONFIRM_MISMATCH)
	 *     현재 비밀번호가 맞아야 한다(400 CURRENT_PASSWORD_MISMATCH). 바꾸면 모든 자동 로그인 토큰을 폐기한다.
	 * @param userId 로그인한 본인의 사용자 ID
	 * @param myInfo 바꿀 정보
	 * @return 수정한 회원 정보 (본인이므로 주소 전체)
	 */
	UserVo updateMyInfo(String userId, MyInfoUpdateVo myInfo);

	/**
	 * 회원 사진을 조회한다. 없는 사용자면 404 USER_NOT_FOUND
	 * @param userId 사용자 ID
	 * @return 사진 바이트 (PNG 또는 JPEG)
	 */
	byte[] getPhoto(String userId);

	/**
	 * 회원 사진을 올린 파일로 바꾼다. 본인(개인정보 수정)과 관리자(어드민 사용자 관리)가 쓴다.
	 * PNG·JPG 가 아니면 400 PHOTO_INVALID_TYPE, 크기 초과는 413 PHOTO_SIZE_EXCEEDED, 없는 사용자면 404 USER_NOT_FOUND
	 * @param userId 사진을 바꿀 사용자 ID
	 * @param photo 사진 파일
	 * @return 바뀐 회원 정보 (사진 버전이 바뀐다)
	 */
	UserVo changePhoto(String userId, MultipartFile photo);

	/**
	 * 회원 사진을 기본 사진(사람 실루엣)으로 되돌린다. 없는 사용자면 404 USER_NOT_FOUND
	 * @param userId 사진을 되돌릴 사용자 ID
	 * @return 바뀐 회원 정보 (사진 버전이 바뀐다)
	 */
	UserVo resetPhoto(String userId);
}
