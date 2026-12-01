package com.example.base.controller;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Locale;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.MessageSourceAccessor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import com.example.base.aop.ExceptionAdvice;
import com.example.base.config.TestMessageSources;
import com.example.base.domain.UserSessionVo;
import com.example.base.exception.BusinessException;
import com.example.base.exception.ErrorCode;
import com.example.base.properties.BoardFileProperties;
import com.example.base.security.RememberMeCookies;
import com.example.base.service.AuthService;
import com.example.base.service.LoginTokenService;

import jakarta.servlet.http.Cookie;

/**
 * AuthControllerTest.java
 * @Description
 * <pre>
 *     로그인·관리자 로그인·로그아웃·로그인 사용자 조회 API 단위 테스트 (MockMvc standalone)
 *       - 로그인하면 새 세션을 만들고, 로그인 상태 유지를 고르면 자동 로그인 쿠키를 발급한다.
 *       - 이 브라우저의 이전 자동 로그인 토큰은 폐기한다.
 *       - 로그아웃하면 세션과 자동 로그인 토큰·쿠키를 없앤다.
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
class AuthControllerTest {

	private static final String LOGIN_BODY = """
		{"userId": "user1", "password": "1", "rememberMe": %s}""";

	private final AuthService authService = mock(AuthService.class);
	private final LoginTokenService loginTokenService = mock(LoginTokenService.class);
	private final UserSessionVo userSessionVo = UserSessionVo.builder().userId("user1").userName("사용자1")
		.userRole("USER")
		.build();

	private LocalValidatorFactoryBean validator;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		MessageSourceAccessor messages = TestMessageSources.accessor();
		validator = TestMessageSources.validator();
		mockMvc = MockMvcBuilders.standaloneSetup(new AuthController(authService, loginTokenService))
			.setControllerAdvice(
				new ExceptionAdvice(new BoardFileProperties(Path.of("uploads"), DataSize.ofMegabytes(10)), messages))
			.setValidator(validator)
			.setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
			.build();
		when(loginTokenService.isEnabled()).thenReturn(true);
		when(loginTokenService.validity()).thenReturn(Duration.ofDays(14));
		when(authService.login(any(), anyString())).thenReturn(userSessionVo);
	}

	@AfterEach
	void tearDown() {
		validator.close();
		SecurityContextHolder.clearContext();
	}

	@Test
	void 로그인하면_세션을_만들고_사용자_정보를_돌려준다() throws Exception {
		MvcResult result = mockMvc.perform(post("/api/auth/v1/login")
			.contentType(MediaType.APPLICATION_JSON).content(LOGIN_BODY.formatted(false)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.userId").value("user1"))
			.andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
			.andReturn();

		assertNotNull(result.getRequest().getSession(false).getAttribute(UserSessionVo.SESSION_KEY));
		verify(loginTokenService, never()).issue(any(), any(), any());
	}

	@Test
	void 로그인_상태_유지를_고르면_자동_로그인_쿠키를_발급하고_이전_토큰은_폐기한다() throws Exception {
		when(loginTokenService.issue("user1", "127.0.0.1", "JUnit")).thenReturn("series:token");

		mockMvc.perform(post("/api/auth/v1/login")
			.cookie(new Cookie(RememberMeCookies.COOKIE_NAME, "old:token"))
			.header(HttpHeaders.USER_AGENT, "JUnit")
			.contentType(MediaType.APPLICATION_JSON).content(LOGIN_BODY.formatted(true)))
			.andExpect(status().isOk())
			.andExpect(header().string(HttpHeaders.SET_COOKIE, Matchers.containsString("series:token")));

		verify(loginTokenService).revoke("old:token");
	}

	@Test
	void 로그인_상태_유지를_고르지_않으면_이전_쿠키를_지운다() throws Exception {
		mockMvc.perform(post("/api/auth/v1/login")
			.cookie(new Cookie(RememberMeCookies.COOKIE_NAME, "old:token"))
			.contentType(MediaType.APPLICATION_JSON).content(LOGIN_BODY.formatted(false)))
			.andExpect(status().isOk())
			.andExpect(header().string(HttpHeaders.SET_COOKIE, Matchers.containsString("Max-Age=0")));

		verify(loginTokenService).revoke("old:token");
	}

	@Test
	void 로그인_실패는_업무_오류로_응답하고_세션을_만들지_않는다() throws Exception {
		when(authService.login(any(), anyString())).thenThrow(new BusinessException(ErrorCode.LOGIN_FAILED));

		MvcResult result = mockMvc.perform(post("/api/auth/v1/login").locale(Locale.KOREAN)
			.contentType(MediaType.APPLICATION_JSON).content(LOGIN_BODY.formatted(false)))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("LOGIN_FAILED"))
			.andReturn();

		assertNull(result.getRequest().getSession(false));
	}

	@Test
	void 아이디나_비밀번호가_비면_400_INVALID_INPUT_이다() throws Exception {
		mockMvc.perform(post("/api/auth/v1/login")
			.contentType(MediaType.APPLICATION_JSON).content("{\"userId\": \"\", \"password\": \"\"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"))
			.andExpect(jsonPath("$.errors.length()").value(2));
	}

	@Test
	void 관리자_로그인은_다른_사용자의_자동_로그인_쿠키만_지운다() throws Exception {
		when(authService.adminLogin(any(), anyString())).thenReturn(userSessionVo);
		when(loginTokenService.revokeUnlessOwner("other:token", "user1")).thenReturn(true);

		mockMvc.perform(post("/api/auth/v1/admin/login")
			.cookie(new Cookie(RememberMeCookies.COOKIE_NAME, "other:token"))
			.contentType(MediaType.APPLICATION_JSON).content(LOGIN_BODY.formatted(true)))
			.andExpect(status().isOk())
			.andExpect(header().string(HttpHeaders.SET_COOKIE, Matchers.containsString("Max-Age=0")));

		verify(loginTokenService, never()).issue(any(), any(), any());
	}

	@Test
	void 관리자_로그인에서_본인_쿠키는_그대로_둔다() throws Exception {
		when(authService.adminLogin(any(), anyString())).thenReturn(userSessionVo);
		when(loginTokenService.revokeUnlessOwner("mine:token", "user1")).thenReturn(false);

		mockMvc.perform(post("/api/auth/v1/admin/login")
			.cookie(new Cookie(RememberMeCookies.COOKIE_NAME, "mine:token"))
			.contentType(MediaType.APPLICATION_JSON).content(LOGIN_BODY.formatted(false)))
			.andExpect(status().isOk())
			.andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
	}

	@Test
	void 로그아웃하면_세션과_자동_로그인_토큰을_없앤다() throws Exception {
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(UserSessionVo.SESSION_KEY, userSessionVo);

		mockMvc.perform(post("/api/auth/v1/logout").session(session)
			.cookie(new Cookie(RememberMeCookies.COOKIE_NAME, "series:token")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(header().string(HttpHeaders.SET_COOKIE, Matchers.containsString("Max-Age=0")));

		verify(loginTokenService).revoke("series:token");
		assertTrue(session.isInvalid());
	}

	@Test
	void 세션이_없어도_로그아웃은_성공한다() throws Exception {
		mockMvc.perform(post("/api/auth/v1/logout"))
			.andExpect(status().isOk())
			.andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));

		verify(loginTokenService, never()).revoke(any());
	}

	@Test
	void 로그인_사용자_정보를_조회한다() throws Exception {
		SecurityContextHolder.getContext().setAuthentication(
			UsernamePasswordAuthenticationToken.authenticated(userSessionVo, null, List.of()));

		mockMvc.perform(get("/api/auth/v1/me"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.userName").value("사용자1"));
	}
}
