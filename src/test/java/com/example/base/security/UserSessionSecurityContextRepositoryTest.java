package com.example.base.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.DeferredSecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpRequestResponseHolder;

import com.example.base.domain.UserSessionVo;

/**
 * UserSessionSecurityContextRepositoryTest.java
 * @Description
 * <pre>
 *     HttpSession 의 로그인 사용자(USER_SESSION)로 보안 컨텍스트를 만드는 저장소 단위 테스트
 *       - 로그인 사용자가 있으면 인증 주체로, 권한은 ROLE_{USER_ROLE} (없으면 ROLE_USER)
 *       - 세션이 없거나, 다른 객체이거나, 사용자 ID 가 비었거나, 무효화된 세션이면 빈 컨텍스트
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
class UserSessionSecurityContextRepositoryTest {

	private final UserSessionSecurityContextRepository repository = new UserSessionSecurityContextRepository();

	private static MockHttpServletRequest requestWithSession(Object sessionValue) {
		MockHttpServletRequest request = new MockHttpServletRequest();
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(UserSessionVo.SESSION_KEY, sessionValue);
		request.setSession(session);
		return request;
	}

	private static List<String> authorities(Authentication authentication) {
		return authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();
	}

	@Test
	void 세션의_로그인_사용자를_인증_주체로_만든다() {
		UserSessionVo userSessionVo = UserSessionVo.builder().userId("admin").userRole("ADMIN").build();
		MockHttpServletRequest request = requestWithSession(userSessionVo);

		DeferredSecurityContext context = repository.loadDeferredContext(request);

		assertFalse(context.isGenerated());
		Authentication authentication = context.get().getAuthentication();
		assertSame(userSessionVo, authentication.getPrincipal());
		assertEquals(List.of("ROLE_ADMIN"), authorities(authentication));
		assertSame(context.get(), context.get());
		assertTrue(repository.containsContext(request));
	}

	@Test
	void 권한이_비었으면_ROLE_USER_로_만든다() {
		MockHttpServletRequest request = requestWithSession(UserSessionVo.builder().userId("user1").build());

		@SuppressWarnings("deprecation") Authentication authentication = repository
			.loadContext(new HttpRequestResponseHolder(request, new MockHttpServletResponse()))
			.getAuthentication();

		assertEquals(List.of("ROLE_USER"), authorities(authentication));
	}

	@Test
	void 세션이_없으면_빈_컨텍스트다() {
		MockHttpServletRequest request = new MockHttpServletRequest();

		DeferredSecurityContext context = repository.loadDeferredContext(request);

		assertTrue(context.isGenerated());
		assertNull(context.get().getAuthentication());
		assertFalse(repository.containsContext(request));
	}

	@Test
	void 세션에_다른_객체나_사용자_ID_가_빈_사용자가_있으면_빈_컨텍스트다() {
		assertFalse(repository.containsContext(requestWithSession("not a user")));
		assertFalse(repository.containsContext(requestWithSession(UserSessionVo.builder().userId(" ").build())));
		assertFalse(repository.containsContext(requestWithSession(null)));
	}

	@Test
	void 무효화된_세션이면_빈_컨텍스트다() {
		MockHttpServletRequest request = requestWithSession(UserSessionVo.builder().userId("user1").build());
		request.getSession(false).invalidate();

		assertFalse(repository.containsContext(request));
	}

	@Test
	void 저장은_하지_않는다() {
		MockHttpServletRequest request = new MockHttpServletRequest();

		repository.saveContext(SecurityContextHolder.createEmptyContext(), request, new MockHttpServletResponse());

		assertNull(request.getSession(false));
	}
}
