package com.example.board.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.multipart.MultipartFile;

import com.example.base.aop.ExceptionAdvice;
import com.example.base.config.TestMessageSources;
import com.example.base.domain.UserSessionVo;
import com.example.base.exception.BusinessException;
import com.example.base.exception.ErrorCode;
import com.example.base.properties.BoardFileProperties;
import com.example.board.domain.MyInfoUpdateVo;
import com.example.board.domain.UserSignupVo;
import com.example.board.domain.UserVo;
import com.example.board.service.UserService;

/**
 * UserControllerTest.java
 * @Description
 * <pre>
 *     회원 가입·회원 정보·개인정보 수정·회원 사진 API 단위 테스트 (MockMvc standalone)
 *       - 회원 가입은 남아 있는 로그인 세션을 먼저 없앤다. multipart 가입은 가입 항목만 바인딩한다.
 *       - 개인정보 수정은 바뀐 이메일을 로그인 세션에도 반영한다.
 *       - 사진은 내용으로 정한 Content-Type 과 private 캐시로 내려준다.
 * </pre>
 * @Author iwlee
 * @Since 2026.12.01
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.12.01        iwlee               최초 생성
 * </pre>
 */
class UserControllerTest {

	private static final String SIGNUP_JSON = """
		{"userId": "newuser", "password": "abcd1234", "passwordConfirm": "abcd1234", "userName": "새사용자",
		"email": "new@example.com", "roadAddrMgtNo": "11110119100006000000200000", "addressDetail": "101호"}""";

	private static final byte[] PNG = {(byte)0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0};

	private final UserService userService = mock(UserService.class);
	private final UserSessionVo loginUserSessionVo = UserSessionVo.builder().userId("user1").email("old@example.com")
		.userRole("USER").build();

	private LocalValidatorFactoryBean validator;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		validator = TestMessageSources.validator();
		mockMvc = MockMvcBuilders.standaloneSetup(new UserController(userService))
			.setControllerAdvice(new ExceptionAdvice(
				new BoardFileProperties(Path.of("uploads"), DataSize.ofMegabytes(10)), TestMessageSources.accessor()))
			.setValidator(validator)
			.setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
			.build();
		SecurityContextHolder.getContext().setAuthentication(
			UsernamePasswordAuthenticationToken.authenticated(loginUserSessionVo, null, List.of()));
	}

	@AfterEach
	void tearDown() {
		validator.close();
		SecurityContextHolder.clearContext();
	}

	private static UserVo userVo(String userId, String email) {
		UserVo userVo = new UserVo();
		userVo.setUserId(userId);
		userVo.setEmail(email);
		return userVo;
	}

	@Test
	void JSON_으로_회원_가입하면_201_이고_남은_세션을_없앤다() throws Exception {
		when(userService.signup(any(), isNull())).thenReturn(userVo("newuser", "new@example.com"));
		MockHttpSession session = new MockHttpSession();

		mockMvc.perform(post("/api/user/v1/signup").session(session)
			.contentType(MediaType.APPLICATION_JSON).content(SIGNUP_JSON))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.userId").value("newuser"));

		assertTrue(session.isInvalid());
	}

	@Test
	void 회원_가입_입력값이_틀리면_400_INVALID_INPUT_이다() throws Exception {
		mockMvc.perform(post("/api/user/v1/signup").locale(Locale.KOREAN)
			.contentType(MediaType.APPLICATION_JSON).content("{\"userId\": \"A\"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}

	@Test
	void 사진과_함께_가입하면_가입_항목만_바인딩한다() throws Exception {
		when(userService.signup(any(), any())).thenReturn(userVo("newuser", "new@example.com"));
		MockMultipartFile photo = new MockMultipartFile("photo", "me.png", MediaType.IMAGE_PNG_VALUE, PNG);

		mockMvc.perform(multipart("/api/user/v1/signup").file(photo)
			.param("userId", "newuser").param("password", "abcd1234").param("passwordConfirm", "abcd1234")
			.param("userName", "새사용자").param("email", "new@example.com")
			.param("roadAddrMgtNo", "11110119100006000000200000").param("zipcode", "99999"))
			.andExpect(status().isCreated());

		ArgumentCaptor<UserSignupVo> captor = ArgumentCaptor.forClass(UserSignupVo.class);
		verify(userService).signup(captor.capture(), any(MultipartFile.class));
		assertEquals("newuser", captor.getValue().getUserId());
		// 서버가 채우는 값(zipcode)은 폼으로 바꿀 수 없다.
		assertNull(captor.getValue().getZipcode());
	}

	@Test
	void 회원_정보를_조회한다() throws Exception {
		when(userService.getUser("user2")).thenReturn(userVo("user2", "u2@example.com"));

		mockMvc.perform(get("/api/user/v1/users/user2"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.email").value("u2@example.com"));
	}

	@Test
	void 없는_회원은_404_USER_NOT_FOUND_이다() throws Exception {
		when(userService.getUser("ghost")).thenThrow(new BusinessException(ErrorCode.USER_NOT_FOUND));

		mockMvc.perform(get("/api/user/v1/users/ghost"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
	}

	@Test
	void 개인정보를_수정하면_바뀐_이메일을_로그인_세션에도_반영한다() throws Exception {
		when(userService.updateMyInfo(eq("user1"), any(MyInfoUpdateVo.class)))
			.thenReturn(userVo("user1", "new@example.com"));
		MockHttpSession session = new MockHttpSession();

		mockMvc.perform(put("/api/user/v1/me").session(session)
			.contentType(MediaType.APPLICATION_JSON).content("{\"email\": \"new@example.com\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.email").value("new@example.com"));

		assertEquals("new@example.com", loginUserSessionVo.getEmail());
		assertEquals(loginUserSessionVo, session.getAttribute(UserSessionVo.SESSION_KEY));
	}

	@Test
	void 사진을_내용의_Content_Type_과_private_캐시로_내려준다() throws Exception {
		when(userService.getPhoto("user1")).thenReturn(PNG);

		mockMvc.perform(get("/api/user/v1/users/user1/photo"))
			.andExpect(status().isOk())
			.andExpect(content().contentType(MediaType.IMAGE_PNG))
			.andExpect(content().bytes(PNG))
			.andExpect(header().string(HttpHeaders.CACHE_CONTROL, "max-age=86400, private"));
	}

	@Test
	void 형식을_알_수_없는_사진은_octet_stream_으로_내려준다() throws Exception {
		when(userService.getPhoto("user1")).thenReturn(new byte[] {1, 2, 3});

		mockMvc.perform(get("/api/user/v1/users/user1/photo"))
			.andExpect(content().contentType(MediaType.APPLICATION_OCTET_STREAM));
	}

	@Test
	void 내_사진을_바꾸고_기본_사진으로_되돌린다() throws Exception {
		when(userService.changePhoto(eq("user1"), any())).thenReturn(userVo("user1", "old@example.com"));
		when(userService.resetPhoto("user1")).thenReturn(userVo("user1", "old@example.com"));
		MockMultipartFile photo = new MockMultipartFile("photo", "me.png", MediaType.IMAGE_PNG_VALUE, PNG);

		mockMvc.perform(multipart(HttpMethod.PUT, "/api/user/v1/me/photo").file(photo))
			.andExpect(status().isOk());
		mockMvc.perform(delete("/api/user/v1/me/photo"))
			.andExpect(status().isOk());

		verify(userService).changePhoto(eq("user1"), any());
		verify(userService).resetPhoto("user1");
	}

	@Test
	void 사진_파트가_없으면_400_INVALID_INPUT_이다() throws Exception {
		mockMvc.perform(multipart(HttpMethod.PUT, "/api/user/v1/me/photo"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}
}
