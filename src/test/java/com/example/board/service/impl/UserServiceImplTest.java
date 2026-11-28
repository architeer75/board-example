package com.example.board.service.impl;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.util.unit.DataSize;

import com.example.base.domain.UserSessionVo;
import com.example.base.exception.BusinessException;
import com.example.base.exception.ErrorCode;
import com.example.base.properties.BoardUserPhotoProperties;
import com.example.base.service.LoginTokenService;
import com.example.board.domain.MyInfoUpdateVo;
import com.example.board.domain.UserSignupVo;
import com.example.board.domain.UserVo;
import com.example.board.domain.ZipcodeVo;
import com.example.board.mapper.UserMapper;
import com.example.board.service.UserPhotoSupport;
import com.example.board.service.ZipcodeService;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

/**
 * UserServiceImplTest.java
 * @Description
 * <pre>
 *     회원 가입·개인정보 수정 입력값 검증과 업무 규칙 단위 테스트 (DB 불필요)
 * </pre>
 * @Author iwlee
 * @Since 2026.11.12
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.12        iwlee               최초 생성
 * 2026.11.12        iwlee               비밀번호 확인 불일치 테스트 추가
 * 2026.11.12        iwlee               주소(가입 시 도로명주소 확인, 조회 시 일부 공개) 테스트 추가
 * 2026.11.12        iwlee               사용자 ID 를 로그인 ID(문자열)로 변경
 * 2026.11.25        iwlee               개인정보 수정(이메일, 주소, 비밀번호) 테스트 추가
 * 2026.11.26        iwlee               회원 사진(기본 사진, 형식 검증, 되돌리기) 테스트 추가
 * 2026.11.26        iwlee               설정 클래스 패키지 변경 (base.config → base.properties)
 * 2026.11.28        iwlee               PostgreSQL 중복 키 오류(소문자 제약 이름) 구분 테스트 추가
 * </pre>
 */
@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

	private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

	private static final String ROAD_ADDR_MGT_NO = "11110119100006000000200000";

	@Mock
	private UserMapper userMapper;

	@Mock
	private ZipcodeService zipcodeService;

	@Mock
	private LoginTokenService loginTokenService;

	private final PasswordEncoder passwordEncoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();

	private final UserPhotoSupport userPhotoSupport = new UserPhotoSupport(
		new BoardUserPhotoProperties(DataSize.ofMegabytes(10)));

	private UserServiceImpl userService;

	@BeforeEach
	void setUp() {
		userService = new UserServiceImpl(userMapper, passwordEncoder, zipcodeService, loginTokenService,
			userPhotoSupport);
	}

	@AfterEach
	void tearDown() {
		SecurityContextHolder.clearContext();
	}

	private static void login(String userId, String role) {
		UserSessionVo session = UserSessionVo.builder().userId(userId).userRole(role).build();
		SecurityContextHolder.getContext().setAuthentication(
			UsernamePasswordAuthenticationToken.authenticated(session, null, List.of()));
	}

	private static UserVo userWithAddress(String userId) {
		UserVo user = new UserVo();
		user.setUserId(userId);
		user.setZipcode("16300");
		user.setAddress("경기도 수원시 장안구 경수대로 1079");
		user.setAddressDetail("101동 1001호");
		return user;
	}

	private static UserSignupVo signup() {
		UserSignupVo vo = new UserSignupVo();
		vo.setUserId("happy_coder");
		vo.setPassword("board1234");
		vo.setPasswordConfirm("board1234");
		vo.setUserName("행복한코더");
		vo.setEmail("happy_coder@example.com");
		vo.setRoadAddrMgtNo(ROAD_ADDR_MGT_NO);
		vo.setAddressDetail("101동 1001호");
		return vo;
	}

	private static Set<String> invalidFields(UserSignupVo vo) {
		return VALIDATOR.validate(vo).stream()
			.map(ConstraintViolation::getPropertyPath)
			.map(Object::toString)
			.collect(Collectors.toSet());
	}

	@Test
	void 올바른_입력값은_검증을_통과한다() {
		assertTrue(invalidFields(signup()).isEmpty());
	}

	@Test
	void 로그인_ID_사용자_이름_이메일은_앞뒤_공백을_지운다() {
		UserSignupVo vo = signup();
		vo.setUserId("  happy_coder ");
		vo.setUserName(" 행복한코더 ");
		vo.setEmail(" happy_coder@example.com ");

		assertEquals("happy_coder", vo.getUserId());
		assertEquals("행복한코더", vo.getUserName());
		assertEquals("happy_coder@example.com", vo.getEmail());
	}

	@Test
	void 입력값_규칙에_맞지_않으면_검증에_실패한다() {
		UserSignupVo vo = new UserSignupVo();
		vo.setUserId("1abc"); // 숫자로 시작
		vo.setPassword("12345678"); // 영문 없음
		vo.setPasswordConfirm(" "); // 공백
		vo.setUserName("a"); // 2자 미만
		vo.setEmail("not-an-email");
		vo.setUserRole("SUPER");
		vo.setRoadAddrMgtNo("123"); // 26자리 숫자가 아님
		vo.setAddressDetail("가".repeat(101));

		assertEquals(Set.of("userId", "password", "passwordConfirm", "userName", "email", "userRole",
			"roadAddrMgtNo", "addressDetail"), invalidFields(vo));
	}

	@Test
	void 로그인_ID는_대문자와_길이_규칙을_지킨다() {
		for (String userId : new String[] {"Happy", "abc", "a".repeat(21), "hap py"}) {
			UserSignupVo vo = signup();
			vo.setUserId(userId);
			assertEquals(Set.of("userId"), invalidFields(vo), userId);
		}
	}

	@Test
	void 비밀번호는_8자_이상_영문과_숫자를_포함하고_공백이_없어야_한다() {
		for (String password : new String[] {"abc123", "abcdefgh", "abcd 1234"}) {
			UserSignupVo vo = signup();
			vo.setPassword(password);
			assertEquals(Set.of("password"), invalidFields(vo), password);
		}
	}

	@Test
	void 비밀번호_확인이_비밀번호와_다르면_가입할_수_없다() {
		UserSignupVo vo = signup();
		vo.setPasswordConfirm("board12345");

		BusinessException ex = assertThrows(BusinessException.class, () -> userService.signup(vo, null));

		assertEquals(ErrorCode.PASSWORD_CONFIRM_MISMATCH, ex.getErrorCode());
		verify(userMapper, never()).insertUser(any());
	}

	@Test
	void 관리자로는_가입할_수_없다() {
		UserSignupVo vo = signup();
		vo.setUserRole("ADMIN");

		BusinessException ex = assertThrows(BusinessException.class, () -> userService.signup(vo, null));

		assertEquals(ErrorCode.SIGNUP_ADMIN_NOT_ALLOWED, ex.getErrorCode());
		verify(userMapper, never()).insertUser(any());
	}

	@Test
	void 이미_있는_로그인_ID_사용자_이름_이메일은_가입할_수_없다() {
		when(userMapper.existsUserId("happy_coder")).thenReturn(true);
		assertEquals(ErrorCode.USER_ID_DUPLICATED,
			assertThrows(BusinessException.class, () -> userService.signup(signup(), null)).getErrorCode());

		when(userMapper.existsUserId("happy_coder")).thenReturn(false);
		when(userMapper.existsUserName("행복한코더")).thenReturn(true);
		assertEquals(ErrorCode.USER_NAME_DUPLICATED,
			assertThrows(BusinessException.class, () -> userService.signup(signup(), null)).getErrorCode());

		when(userMapper.existsUserName("행복한코더")).thenReturn(false);
		when(userMapper.existsEmail("happy_coder@example.com")).thenReturn(true);
		assertEquals(ErrorCode.EMAIL_DUPLICATED,
			assertThrows(BusinessException.class, () -> userService.signup(signup(), null)).getErrorCode());

		verify(userMapper, never()).insertUser(any());
	}

	@Test
	void 가입하면_비밀번호를_해시해_등록한다() {
		UserSignupVo vo = signup();
		vo.setUserRole("USER");
		ZipcodeVo address = new ZipcodeVo();
		address.setZipcode("03171");
		address.setRoadAddr("서울특별시 종로구 세종대로 209");
		when(zipcodeService.getAddress(ROAD_ADDR_MGT_NO)).thenReturn(address);
		UserVo created = new UserVo();
		when(userMapper.selectUser("happy_coder")).thenReturn(created);

		assertSame(created, userService.signup(vo, null));

		assertEquals("03171", vo.getZipcode());
		assertEquals("서울특별시 종로구 세종대로 209", vo.getAddress());
		assertEquals("101동 1001호", vo.getAddressDetail());

		assertTrue(vo.getPassword().startsWith("{bcrypt}"));
		assertTrue(passwordEncoder.matches("board1234", vo.getPassword()));
		verify(userMapper).insertUser(vo);
	}

	@Test
	void 사진을_올리지_않고_가입하면_기본_사진을_넣는다() {
		when(zipcodeService.getAddress(ROAD_ADDR_MGT_NO)).thenReturn(new ZipcodeVo());
		UserSignupVo vo = signup();

		userService.signup(vo, null);

		assertArrayEquals(userPhotoSupport.defaultPhoto(), vo.getPhoto());
		verify(userMapper).insertUser(vo);
	}

	@Test
	void PNG_JPG가_아닌_사진으로는_가입할_수_없다() {
		when(zipcodeService.getAddress(ROAD_ADDR_MGT_NO)).thenReturn(new ZipcodeVo());
		MockMultipartFile photo = new MockMultipartFile("photo", "me.png", "image/png", "not an image".getBytes());

		BusinessException ex = assertThrows(BusinessException.class, () -> userService.signup(signup(), photo));

		assertEquals(ErrorCode.PHOTO_INVALID_TYPE, ex.getErrorCode());
		verify(userMapper, never()).insertUser(any());
	}

	@Test
	void 사진을_기본_사진으로_되돌린다() {
		when(userMapper.updatePhoto(eq("happy_coder"), any())).thenReturn(1);

		userService.resetPhoto("happy_coder");

		verify(userMapper).updatePhoto("happy_coder", userPhotoSupport.defaultPhoto());
	}

	@Test
	void 없는_사용자의_사진은_바꿀_수_없다() {
		BusinessException ex = assertThrows(BusinessException.class, () -> userService.resetPhoto("nobody"));

		assertEquals(ErrorCode.USER_NOT_FOUND, ex.getErrorCode());
	}

	@Test
	void 없는_사용자의_사진은_조회할_수_없다() {
		BusinessException ex = assertThrows(BusinessException.class, () -> userService.getPhoto("nobody"));

		assertEquals(ErrorCode.USER_NOT_FOUND, ex.getErrorCode());
	}

	@Test
	void 고른_주소가_없으면_가입할_수_없다() {
		when(zipcodeService.getAddress(ROAD_ADDR_MGT_NO)).thenThrow(new BusinessException(ErrorCode.ADDRESS_NOT_FOUND));

		BusinessException ex = assertThrows(BusinessException.class, () -> userService.signup(signup(), null));

		assertEquals(ErrorCode.ADDRESS_NOT_FOUND, ex.getErrorCode());
		verify(userMapper, never()).insertUser(any());
	}

	@Test
	void 주소를_고르지_않으면_안내를_한_번만_보여_준다() {
		for (String roadAddrMgtNo : new String[] {null, ""}) {
			UserSignupVo vo = signup();
			vo.setRoadAddrMgtNo(roadAddrMgtNo);
			assertEquals(1, VALIDATOR.validate(vo).size(), String.valueOf(roadAddrMgtNo));
		}
	}

	@Test
	void 상세_주소를_비우면_NULL로_저장한다() {
		UserSignupVo vo = signup();
		vo.setAddressDetail("   ");

		assertEquals(null, vo.getAddressDetail());
	}

	@Test
	void 동시에_같은_사용자_ID로_가입해_PK에_걸리면_사용자_ID_중복이다() {
		when(zipcodeService.getAddress(ROAD_ADDR_MGT_NO)).thenReturn(new ZipcodeVo());
		when(userMapper.insertUser(any()))
			.thenThrow(new DuplicateKeyException("Duplicate entry 'happy_coder' for key 'tb_board_user.PRIMARY'"));

		assertEquals(ErrorCode.USER_ID_DUPLICATED,
			assertThrows(BusinessException.class, () -> userService.signup(signup(), null)).getErrorCode());
	}

	@Test
	void PostgreSQL_의_소문자_제약_이름으로도_중복_값을_구분한다() {
		// PostgreSQL 은 따옴표 없이 만든 제약 이름(PK_USER, UK_USER_*)을 소문자로 저장해 오류 문구에도 소문자로 쓴다.
		when(zipcodeService.getAddress(ROAD_ADDR_MGT_NO)).thenReturn(new ZipcodeVo());
		String pgMessage = "ERROR: duplicate key value violates unique constraint \"%s\"";
		when(userMapper.insertUser(any()))
			.thenThrow(new DuplicateKeyException(pgMessage.formatted("pk_user")))
			.thenThrow(new DuplicateKeyException(pgMessage.formatted("uk_user_name")))
			.thenThrow(new DuplicateKeyException(pgMessage.formatted("uk_user_email")));

		List<ErrorCode> codes = new ArrayList<>();
		for (int i = 0; i < 3; i++) {
			codes.add(assertThrows(BusinessException.class, () -> userService.signup(signup(), null)).getErrorCode());
		}

		assertEquals(List.of(ErrorCode.USER_ID_DUPLICATED, ErrorCode.USER_NAME_DUPLICATED, ErrorCode.EMAIL_DUPLICATED),
			codes);
	}

	@Test
	void 사용자_제약이_아닌_중복_키_오류는_그대로_던진다() {
		when(zipcodeService.getAddress(ROAD_ADDR_MGT_NO)).thenReturn(new ZipcodeVo());
		DuplicateKeyException original = new DuplicateKeyException(
			"duplicate key value violates unique constraint \"uk_other\"");
		when(userMapper.insertUser(any())).thenThrow(original);

		assertSame(original, assertThrows(DuplicateKeyException.class, () -> userService.signup(signup(), null)));
	}

	@Test
	void 동시에_같은_값으로_가입해_UNIQUE_KEY에_걸리면_중복_오류로_바꾼다() {
		when(zipcodeService.getAddress(ROAD_ADDR_MGT_NO)).thenReturn(new ZipcodeVo());
		when(userMapper.insertUser(any()))
			.thenThrow(new DuplicateKeyException("Duplicate entry 'x' for key 'tb_board_user.UK_USER_EMAIL'"));

		BusinessException ex = assertThrows(BusinessException.class, () -> userService.signup(signup(), null));

		assertEquals(ErrorCode.EMAIL_DUPLICATED, ex.getErrorCode());
		verify(userMapper, never()).selectUser(any());
	}

	@Test
	void 없는_회원은_조회할_수_없다() {
		BusinessException ex = assertThrows(BusinessException.class, () -> userService.getUser("nobody"));

		assertEquals(ErrorCode.USER_NOT_FOUND, ex.getErrorCode());
		assertFalse(ex.getMessage().isEmpty());
	}

	@Test
	void 본인과_관리자는_주소를_모두_본다() {
		when(userMapper.selectUser("happy_coder")).thenAnswer(invocation -> userWithAddress("happy_coder"));

		login("happy_coder", "USER");
		UserVo mine = userService.getUser("happy_coder");
		assertEquals("경기도 수원시 장안구 경수대로 1079", mine.getAddress());
		assertEquals("101동 1001호", mine.getAddressDetail());
		assertFalse(mine.isAddressMasked());

		login("system", "ADMIN");
		assertEquals("16300", userService.getUser("happy_coder").getZipcode());

		// 주소창에 대문자로 넣어도 본인이다. (사용자 ID 는 대소문자 구분 없음)
		login("happy_coder", "USER");
		when(userMapper.selectUser("Happy_Coder")).thenAnswer(invocation -> userWithAddress("happy_coder"));
		assertFalse(userService.getUser("Happy_Coder").isAddressMasked());
	}

	@Test
	void 다른_사용자에게는_시도_시군구까지만_보여_준다() {
		when(userMapper.selectUser("happy_coder")).thenReturn(userWithAddress("happy_coder"));
		login("other_user", "USER");

		UserVo other = userService.getUser("happy_coder");

		assertEquals("경기도 수원시 장안구", other.getAddress());
		assertEquals(null, other.getZipcode());
		assertEquals(null, other.getAddressDetail());
		assertTrue(other.isAddressMasked());
	}

	@Test
	void 주소의_시도_시군구를_뽑는다() {
		assertEquals("서울특별시 종로구", UserServiceImpl.regionOf("서울특별시 종로구 세종대로 209"));
		assertEquals("세종특별자치시", UserServiceImpl.regionOf("세종특별자치시 한누리대로 1811"));
		assertEquals("경기도 양평군", UserServiceImpl.regionOf("경기도 양평군 양평읍 양근로 1"));
		assertEquals("경상남도 통영시", UserServiceImpl.regionOf("경상남도 통영시 산양일주로 수상 1461-132"));
	}

	/** 비밀번호를 바꾸지 않는 개인정보 수정 요청 (현재 비밀번호 "1") */
	private static MyInfoUpdateVo myInfo() {
		MyInfoUpdateVo vo = new MyInfoUpdateVo();
		vo.setEmail("happy_coder@example.com");
		vo.setAddressDetail("202동 303호");
		return vo;
	}

	private static Set<String> invalidFields(MyInfoUpdateVo vo) {
		return VALIDATOR.validate(vo).stream()
			.map(ConstraintViolation::getPropertyPath)
			.map(Object::toString)
			.collect(Collectors.toSet());
	}

	@Test
	void 개인정보_수정은_새_비밀번호와_새_주소를_비워도_검증을_통과한다() {
		MyInfoUpdateVo vo = myInfo();
		vo.setPassword("");

		assertTrue(invalidFields(vo).isEmpty());
		assertFalse(vo.isPasswordChange());
	}

	@Test
	void 개인정보_수정의_새_비밀번호와_주소는_회원_가입과_같은_규칙이다() {
		MyInfoUpdateVo vo = myInfo();
		vo.setEmail("not-email");
		vo.setPassword("short1");
		vo.setRoadAddrMgtNo("");

		assertEquals(Set.of("email", "password", "roadAddrMgtNo"), invalidFields(vo));
	}

	@Test
	void 비밀번호와_주소를_바꾸지_않으면_이메일과_상세_주소만_바꾼다() {
		when(userMapper.selectPassword("happy_coder")).thenReturn(passwordEncoder.encode("1"));
		UserVo updated = new UserVo();
		updated.setEmail("happy_coder@example.com");
		when(userMapper.selectUser("happy_coder")).thenReturn(updated);
		MyInfoUpdateVo vo = myInfo();

		assertSame(updated, userService.updateMyInfo("happy_coder", vo));

		assertEquals("happy_coder", vo.getUserId());
		assertEquals(null, vo.getAddress());
		assertEquals(null, vo.getPassword());
		verify(userMapper).updateMyInfo(vo);
		verify(zipcodeService, never()).getAddress(any());
		verify(loginTokenService, never()).revokeAll(any());
	}

	@Test
	void 새_주소를_고르면_우편번호와_기본_주소를_바꾼다() {
		when(userMapper.selectPassword("happy_coder")).thenReturn(passwordEncoder.encode("1"));
		ZipcodeVo address = new ZipcodeVo();
		address.setZipcode("03171");
		address.setRoadAddr("서울특별시 종로구 세종대로 209");
		when(zipcodeService.getAddress(ROAD_ADDR_MGT_NO)).thenReturn(address);
		MyInfoUpdateVo vo = myInfo();
		vo.setRoadAddrMgtNo(ROAD_ADDR_MGT_NO);

		userService.updateMyInfo("happy_coder", vo);

		assertEquals("03171", vo.getZipcode());
		assertEquals("서울특별시 종로구 세종대로 209", vo.getAddress());
		verify(userMapper).updateMyInfo(vo);
	}

	@Test
	void 비밀번호를_바꾸면_해시해_저장하고_자동_로그인을_모두_끊는다() {
		when(userMapper.selectPassword("happy_coder")).thenReturn(passwordEncoder.encode("1"));
		MyInfoUpdateVo vo = myInfo();
		vo.setCurrentPassword("1");
		vo.setPassword("board1234");
		vo.setPasswordConfirm("board1234");

		userService.updateMyInfo("happy_coder", vo);

		assertTrue(vo.getPassword().startsWith("{bcrypt}"));
		assertTrue(passwordEncoder.matches("board1234", vo.getPassword()));
		verify(userMapper).updateMyInfo(vo);
		verify(loginTokenService).revokeAll("happy_coder");
	}

	@Test
	void 현재_비밀번호가_틀리거나_비어_있으면_비밀번호를_바꿀_수_없다() {
		when(userMapper.selectPassword("happy_coder")).thenReturn(passwordEncoder.encode("1"));
		for (String currentPassword : new String[] {null, "", "2"}) {
			MyInfoUpdateVo vo = myInfo();
			vo.setCurrentPassword(currentPassword);
			vo.setPassword("board1234");
			vo.setPasswordConfirm("board1234");

			BusinessException ex = assertThrows(BusinessException.class,
				() -> userService.updateMyInfo("happy_coder", vo));

			assertEquals(ErrorCode.CURRENT_PASSWORD_MISMATCH, ex.getErrorCode(), String.valueOf(currentPassword));
		}
		verify(userMapper, never()).updateMyInfo(any());
		verify(loginTokenService, never()).revokeAll(any());
	}

	@Test
	void 새_비밀번호_확인이_다르면_바꿀_수_없다() {
		when(userMapper.selectPassword("happy_coder")).thenReturn(passwordEncoder.encode("1"));
		MyInfoUpdateVo vo = myInfo();
		vo.setCurrentPassword("1");
		vo.setPassword("board1234");
		vo.setPasswordConfirm("board12345");

		BusinessException ex = assertThrows(BusinessException.class, () -> userService.updateMyInfo("happy_coder", vo));

		assertEquals(ErrorCode.PASSWORD_CONFIRM_MISMATCH, ex.getErrorCode());
		verify(userMapper, never()).updateMyInfo(any());
	}

	@Test
	void 다른_사용자가_쓰는_이메일로는_바꿀_수_없다() {
		when(userMapper.selectPassword("happy_coder")).thenReturn(passwordEncoder.encode("1"));
		when(userMapper.existsEmailOfOthers("happy_coder@example.com", "happy_coder")).thenReturn(true);

		BusinessException ex = assertThrows(BusinessException.class,
			() -> userService.updateMyInfo("happy_coder", myInfo()));

		assertEquals(ErrorCode.EMAIL_DUPLICATED, ex.getErrorCode());
		verify(userMapper, never()).updateMyInfo(any());
	}

	@Test
	void 없는_사용자의_개인정보는_바꿀_수_없다() {
		BusinessException ex = assertThrows(BusinessException.class,
			() -> userService.updateMyInfo("nobody", myInfo()));

		assertEquals(ErrorCode.USER_NOT_FOUND, ex.getErrorCode());
		verify(userMapper, never()).updateMyInfo(any());
	}
}
