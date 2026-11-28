package com.example.base.security;

import java.util.List;

import org.apache.commons.lang3.StringUtils;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.DeferredSecurityContext;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpRequestResponseHolder;
import org.springframework.security.web.context.SecurityContextRepository;

import com.example.base.domain.UserSessionVo;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;

/**
 * UserSessionSecurityContextRepository.java
 * @Description
 * <pre>
 *     HttpSession 의 UserSessionVo 로 Spring Security 인증 정보를 만드는 SecurityContextRepository
 *       - 로그인 세션 정보의 원본은 HttpSession 의 USER_SESSION 속성(UserSessionVo) 하나뿐이다.
 *         Spring Security 기본 방식(SPRING_SECURITY_CONTEXT 속성)으로 따로 저장하지 않으므로
 *         두 곳의 세션 정보가 어긋날 일이 없다.
 *       - 요청마다 UserSessionVo 를 principal 로 하는 인증 토큰을 만든다. (권한: ROLE_{USER_ROLE})
 *       - 세션을 만들지 않는다. 세션은 로그인(AuthController)에서만 만든다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.09
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.09        iwlee               최초 생성
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * </pre>
 */
@Slf4j
public class UserSessionSecurityContextRepository implements SecurityContextRepository {

	@Override
	public DeferredSecurityContext loadDeferredContext(HttpServletRequest request) {
		return new DeferredSecurityContext() {

			private SecurityContext context;

			@Override
			public SecurityContext get() {
				if (context == null) {
					context = readContext(request);
				}
				return context;
			}

			@Override
			public boolean isGenerated() {
				return get().getAuthentication() == null;
			}
		};
	}

	/**
	 * 세션의 로그인 사용자로 보안 컨텍스트를 만든다.
	 * @param requestResponseHolder 요청·응답
	 * @return 로그인 사용자를 인증 주체로 담은 보안 컨텍스트 (세션이 없으면 빈 컨텍스트)
	 * @deprecated Spring Security 6 부터는 loadDeferredContext 를 쓴다. (인터페이스 구현을 위해 남겨 둔다)
	 */
	@Override
	@Deprecated
	public SecurityContext loadContext(HttpRequestResponseHolder requestResponseHolder) {
		return readContext(requestResponseHolder.getRequest());
	}

	/**
	 * 로그인/로그아웃은 AuthController 가 HttpSession 에 직접 반영하므로 여기서는 저장하지 않는다.
	 * @param context 보안 컨텍스트
	 * @param request 요청
	 * @param response 응답
	 */
	@Override
	public void saveContext(SecurityContext context, HttpServletRequest request, HttpServletResponse response) {
		// no-op
	}

	@Override
	public boolean containsContext(HttpServletRequest request) {
		return getUserSession(request) != null;
	}

	private SecurityContext readContext(HttpServletRequest request) {
		SecurityContext context = SecurityContextHolder.createEmptyContext();
		UserSessionVo userSession = getUserSession(request);
		if (userSession != null) {
			String role = "ROLE_" + StringUtils.defaultIfBlank(userSession.getUserRole(), "USER");
			context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
				userSession, null, List.of(new SimpleGrantedAuthority(role))));
		}
		return context;
	}

	private UserSessionVo getUserSession(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session == null) {
			return null;
		}
		try {
			Object value = session.getAttribute(UserSessionVo.SESSION_KEY);
			if (value instanceof UserSessionVo userSession && userSession.validate()) {
				return userSession;
			}
			if (value != null) {
				log.warn("올바르지 않은 세션 객체 [{}] {}", session.getId(), value.getClass().getName());
			}
		} catch (IllegalStateException e) {
			// 이 요청 처리 중에 세션이 무효화된 경우
			log.debug("이미 무효화된 세션: {}", e.getMessage());
		}
		return null;
	}
}
