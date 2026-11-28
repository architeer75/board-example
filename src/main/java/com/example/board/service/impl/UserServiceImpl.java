package com.example.board.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.example.base.domain.UserSessionVo;
import com.example.base.exception.BusinessException;
import com.example.base.exception.ErrorCode;
import com.example.base.service.LoginTokenService;
import com.example.base.utils.SessionUtils;
import com.example.board.domain.MyInfoUpdateVo;
import com.example.board.domain.UserSignupVo;
import com.example.board.domain.UserVo;
import com.example.board.domain.ZipcodeVo;
import com.example.board.mapper.UserMapper;
import com.example.board.service.UserPhotoSupport;
import com.example.board.service.UserService;
import com.example.board.service.ZipcodeService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * UserServiceImpl.java
 * @Description
 * <pre>
 *     회원 서비스 구현
 *       - 입력값 형식(필수, 길이, 사용자 ID·비밀번호 규칙, 이메일 형식)은 UserSignupVo 의 Bean Validation 으로 검증하고
 *         여기서는 업무 규칙(비밀번호 확인 일치, ADMIN 가입 불가, 중복, 주소 존재)을 검증한다.
 *       - 주소 : 화면이 보낸 도로명주소관리번호로 TB_ZIPCODE 에서 우편번호·도로명주소를 찾아 저장한다.
 *       - 회원 정보 조회 : 주소는 본인과 관리자에게만 모두 보여 주고, 다른 사용자에게는 시도·시군구까지만 보여 준다.
 *       - 개인정보 수정 : 로그인 세션의 본인만 바꾼다. 새 비밀번호는 현재 비밀번호를 확인한 뒤에만 저장하고,
 *         바꾸면 모든 자동 로그인 토큰을 폐기한다. (예전 비밀번호를 아는 사람이 만든 자동 로그인을 끊는다)
 *       - 비밀번호는 PasswordEncoder({bcrypt}...)로 해시해 저장한다.
 *       - 회원 사진 : TB_BOARD_USER.PHOTO(MEDIUMBLOB)에 파일 내용을 그대로 저장한다. (BLOB CRUD 예제)
 *         가입할 때 올리지 않았거나 기본 사진으로 되돌리면 기본 사진(사람 실루엣)을 넣으므로 PHOTO 는 늘 값이 있다.
 *         검증은 가입 정보 검증을 모두 통과한 뒤에 한다. (사진 파일을 읽기 전에 싼 검사로 먼저 거른다)
 *       - 중복 검사와 INSERT 사이에 다른 사람이 같은 값으로 가입하면 UNIQUE KEY 위반(DuplicateKeyException)이 나므로
 *         제약 이름으로 같은 오류 코드로 바꿔 준다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.12
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.12        iwlee               최초 생성
 * 2026.11.12        iwlee               비밀번호 확인 일치 검증 추가
 * 2026.11.12        iwlee               주소 추가 (가입 시 도로명주소 확인, 조회 시 본인·관리자 외에는 일부만 공개)
 * 2026.11.12        iwlee               사용자 ID 를 로그인 ID(문자열)로 변경 (일련번호 USER_ID 제거)
 * 2026.11.25        iwlee               개인정보 수정(이메일, 주소, 비밀번호) 추가
 * 2026.11.26        iwlee               회원 사진(가입 시 등록, 조회, 변경, 기본 사진으로 되돌리기) 추가
 * 2026.11.26        iwlee               사진 조회를 매퍼의 Optional 반환으로 변경
 * 2026.11.28        iwlee               중복 키 오류 구분에 PostgreSQL 제약 이름(소문자 pk_user, uk_user_*) 추가
 * </pre>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

	/** 주소의 시도·시군구 낱말 (예: 서울특별시 / 수원시 장안구 / 양평군) */
	private static final Pattern REGION_WORD = Pattern.compile(".+(시|군|구)$");

	private final UserMapper userMapper;
	private final PasswordEncoder passwordEncoder;
	private final ZipcodeService zipcodeService;
	private final LoginTokenService loginTokenService;
	private final UserPhotoSupport userPhotoSupport;

	@Override
	@Transactional
	public UserVo signup(UserSignupVo signup, MultipartFile photo) {
		if (!signup.getPassword().equals(signup.getPasswordConfirm())) {
			throw new BusinessException(ErrorCode.PASSWORD_CONFIRM_MISMATCH);
		}
		if (UserSessionVo.ROLE_ADMIN.equals(signup.getUserRole())) {
			throw new BusinessException(ErrorCode.SIGNUP_ADMIN_NOT_ALLOWED);
		}
		if (userMapper.existsUserId(signup.getUserId())) {
			throw new BusinessException(ErrorCode.USER_ID_DUPLICATED);
		}
		if (userMapper.existsUserName(signup.getUserName())) {
			throw new BusinessException(ErrorCode.USER_NAME_DUPLICATED);
		}
		if (userMapper.existsEmail(signup.getEmail())) {
			throw new BusinessException(ErrorCode.EMAIL_DUPLICATED);
		}
		ZipcodeVo address = zipcodeService.getAddress(signup.getRoadAddrMgtNo());
		signup.setZipcode(address.getZipcode());
		signup.setAddress(address.getRoadAddr());
		signup.setPhoto(photo == null ? userPhotoSupport.defaultPhoto() : userPhotoSupport.read(photo));

		signup.setPassword(passwordEncoder.encode(signup.getPassword()));
		try {
			userMapper.insertUser(signup);
		} catch (DuplicateKeyException ex) {
			throw toDuplicateException(ex);
		}
		log.info("회원 가입 [{}] 사진 {}", signup.getUserId(), photo == null ? "기본" : photo.getOriginalFilename());

		return userMapper.selectUser(signup.getUserId());
	}

	@Override
	public UserVo getUser(String userId) {
		UserVo user = userMapper.selectUser(userId);
		if (user == null) {
			throw new BusinessException(ErrorCode.USER_NOT_FOUND);
		}
		boolean owner = SessionUtils.getUserId().map(userId::equalsIgnoreCase).orElse(false);
		if (!owner && !SessionUtils.isAdmin() && user.getAddress() != null) {
			user.setAddress(regionOf(user.getAddress()));
			user.setZipcode(null);
			user.setAddressDetail(null);
			user.setAddressMasked(true);
		}
		return user;
	}

	@Override
	@Transactional
	public UserVo updateMyInfo(String userId, MyInfoUpdateVo myInfo) {
		String passwordHash = userMapper.selectPassword(userId);
		if (passwordHash == null) {
			throw new BusinessException(ErrorCode.USER_NOT_FOUND);
		}
		myInfo.setUserId(userId);

		if (myInfo.isPasswordChange()) {
			if (!myInfo.getPassword().equals(myInfo.getPasswordConfirm())) {
				throw new BusinessException(ErrorCode.PASSWORD_CONFIRM_MISMATCH);
			}
			// 현재 비밀번호를 비웠거나 틀린 경우를 구분하지 않는다. (어느 쪽이든 다시 입력하면 된다)
			if (StringUtils.isEmpty(myInfo.getCurrentPassword())
				|| !passwordEncoder.matches(myInfo.getCurrentPassword(), passwordHash)) {
				throw new BusinessException(ErrorCode.CURRENT_PASSWORD_MISMATCH);
			}
		}
		if (userMapper.existsEmailOfOthers(myInfo.getEmail(), userId)) {
			throw new BusinessException(ErrorCode.EMAIL_DUPLICATED);
		}
		if (myInfo.getRoadAddrMgtNo() != null) {
			ZipcodeVo address = zipcodeService.getAddress(myInfo.getRoadAddrMgtNo());
			myInfo.setZipcode(address.getZipcode());
			myInfo.setAddress(address.getRoadAddr());
		}
		if (myInfo.isPasswordChange()) {
			myInfo.setPassword(passwordEncoder.encode(myInfo.getPassword()));
		}

		try {
			userMapper.updateMyInfo(myInfo);
		} catch (DuplicateKeyException ex) {
			throw toDuplicateException(ex);
		}
		// 비밀번호가 바뀌면 예전 비밀번호로 만든 자동 로그인(다른 기기 포함)을 모두 끊는다. 지금 로그인 세션은 그대로 쓴다.
		if (myInfo.isPasswordChange()) {
			loginTokenService.revokeAll(userId);
		}
		log.info("개인정보 수정 [{}] 주소 변경 {}, 비밀번호 변경 {}", userId, myInfo.getAddress() != null,
			myInfo.isPasswordChange());

		return userMapper.selectUser(userId);
	}

	@Override
	public byte[] getPhoto(String userId) {
		return userMapper.selectPhoto(userId)
			.orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
	}

	@Override
	@Transactional
	public UserVo changePhoto(String userId, MultipartFile photo) {
		byte[] content = userPhotoSupport.read(photo);
		updatePhoto(userId, content);
		log.info("사진 변경 [{}] {} ({} bytes)", userId, photo.getOriginalFilename(), content.length);
		return userMapper.selectUser(userId);
	}

	@Override
	@Transactional
	public UserVo resetPhoto(String userId) {
		updatePhoto(userId, userPhotoSupport.defaultPhoto());
		log.info("사진을 기본 사진으로 되돌림 [{}]", userId);
		return userMapper.selectUser(userId);
	}

	private void updatePhoto(String userId, byte[] photo) {
		if (userMapper.updatePhoto(userId, photo) == 0) {
			throw new BusinessException(ErrorCode.USER_NOT_FOUND);
		}
	}

	/**
	 * 주소의 앞부분 시도·시군구 (예: "서울특별시 종로구 세종대로 209" → "서울특별시 종로구",
	 * "경기도 수원시 장안구 ..." → "경기도 수원시 장안구", "세종특별자치시 한누리대로 1811" → "세종특별자치시")
	 */
	static String regionOf(String address) {
		String[] words = StringUtils.split(address, ' ');
		List<String> region = new ArrayList<>();
		region.add(words[0]);
		for (int i = 1; i < words.length && REGION_WORD.matcher(words[i]).matches(); i++) {
			region.add(words[i]);
		}
		return String.join(" ", region);
	}

	/**
	 * 제약 이름(db/schema, db/postgresql/schema 의 tb_board_user.sql)으로 어느 값이 중복인지 구분한다.
	 *   - MySQL      : Duplicate entry 'x' for key 'tb_board_user.PRIMARY' / 'tb_board_user.UK_USER_EMAIL'
	 *   - PostgreSQL : duplicate key value violates unique constraint "pk_user" / "uk_user_email"
	 * PostgreSQL 은 따옴표 없이 만든 제약 이름을 소문자로 저장하므로 대소문자를 무시하고 비교한다.
	 */
	private BusinessException toDuplicateException(DuplicateKeyException ex) {
		String message = String.valueOf(ex.getMostSpecificCause().getMessage()).toUpperCase(Locale.ROOT);
		if (message.contains("PRIMARY") || message.contains("PK_USER")) {
			return new BusinessException(ErrorCode.USER_ID_DUPLICATED);
		}
		if (message.contains("UK_USER_NAME")) {
			return new BusinessException(ErrorCode.USER_NAME_DUPLICATED);
		}
		if (message.contains("UK_USER_EMAIL")) {
			return new BusinessException(ErrorCode.EMAIL_DUPLICATED);
		}
		throw ex;
	}
}
