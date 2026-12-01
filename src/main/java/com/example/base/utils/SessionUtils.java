package com.example.base.utils;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.example.base.domain.UserSessionVo;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * SessionUtils.java
 * @Description
 * <pre>
 *     로그인 사용자 세션 조회 유틸리티
 *       - 현재 요청의 Spring Security 인증 주체(principal)인 UserSessionVo 를 꺼낸다.
 *         (UserSessionSecurityContextRepository 가 요청마다 HttpSession 의 UserSessionVo 를 올려 둔다)
 *       - HttpServletRequest 없이 서비스/MyBatis 계층 어디서나 쓸 수 있다.
 *       - SecurityContext 는 요청 스레드에 묶여 있으므로 @Async 등 다른 스레드에서는 비어 있다.
 *       - 로그인 세션 시작(startSession)은 로그인 API 와 자동 로그인 필터가 함께 쓴다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.28
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.28        iwlee               최초 생성
 * 2026.11.30        iwlee               XxxVo 타입 파라미터 이름을 xxxVo 로 통일
 * 2026.11.30        iwlee               XxxVo 타입 지역 변수 이름을 xxxVo 로 통일
 * 2026.12.01        iwlee               로그인 세션 종료(endSession) 추가 (AuthController·UserController 에서 이동)
 * </pre>
 */
public final class SessionUtils {

	/**
	 * 비밀번호를 맞혀 열어 둔 비밀글 ID 목록의 HttpSession 속성 이름.
	 * 세션에 두므로 로그아웃·다시 로그인(startSession 이 새 세션을 만든다)·세션 만료 때 함께 사라진다.
	 */
	public static final String UNLOCKED_SECRET_POSTS = "UNLOCKED_SECRET_POSTS";

	private SessionUtils() {
	}

	/**
	 * 로그인 사용자 세션 정보를 꺼낸다.
	 * @return 로그인 사용자, 로그인하지 않았거나 요청 스레드가 아니면 empty
	 */
	public static Optional<UserSessionVo> getUserSession() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication != null && authentication.getPrincipal() instanceof UserSessionVo userSessionVo) {
			return Optional.of(userSessionVo);
		}
		return Optional.empty();
	}

	/**
	 * 로그인 사용자가 관리자 권한을 쓸 수 있는지 알려 준다. 관리자(USER_ROLE = ADMIN)라도 자동 로그인 세션이면 false 다.
	 * 관리자 기능은 관리자 로그인으로 비밀번호를 다시 확인한 세션에서만 쓴다.
	 * @return 관리자 권한을 쓸 수 있으면 true
	 */
	public static boolean isAdmin() {
		return getUserSession().map(UserSessionVo::isAdmin).orElse(false);
	}

	/**
	 * 로그인 사용자 ID 를 꺼낸다.
	 * @return 사용자 ID (TB_BOARD_USER.USER_ID = 로그인 ID), 로그인하지 않았으면 empty
	 */
	public static Optional<String> getUserId() {
		return getUserSession().map(UserSessionVo::getUserId);
	}

	/**
	 * 요청의 HttpSession 에 로그인 사용자(USER_SESSION)가 있는지 확인한다. Spring Security 처리 전에도 쓸 수 있다.
	 * @param request 요청
	 * @return 로그인 사용자가 있으면 true
	 */
	public static boolean hasUserSession(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session == null) {
			return false;
		}
		try {
			return session.getAttribute(UserSessionVo.SESSION_KEY) instanceof UserSessionVo userSessionVo
				&& userSessionVo.validate();
		} catch (IllegalStateException e) {
			// 이 요청 처리 중에 세션이 무효화된 경우
			return false;
		}
	}

	/**
	 * 로그인 세션을 시작한다. 기존 세션을 버리고 새 세션(새 세션 ID)에 로그인 사용자를 보관한다. (세션 고정 공격 방지)
	 * @param request 요청
	 * @param userSessionVo 보관할 로그인 사용자
	 * @return 보관한 로그인 사용자
	 */
	public static UserSessionVo startSession(HttpServletRequest request, UserSessionVo userSessionVo) {
		HttpSession oldSession = request.getSession(false);
		if (oldSession != null) {
			oldSession.invalidate();
		}
		HttpSession session = request.getSession(true);
		session.setAttribute(UserSessionVo.SESSION_KEY, userSessionVo);
		return userSessionVo;
	}

	/**
	 * 로그인 세션을 끝낸다. HttpSession 을 무효화하고, 이 요청 스레드의 인증 정보(SecurityContext)도 비운다.
	 * 세션만 지우면 이 요청이 끝날 때까지는 SecurityContext 에 로그인 사용자가 남아 있으므로 둘을 함께 정리한다.
	 * (로그아웃, 회원 가입 전 남은 세션 정리. 세션이 없으면 아무 일도 하지 않는다)
	 * @param request 요청
	 */
	public static void endSession(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session != null) {
			session.invalidate();
		}
		SecurityContextHolder.clearContext();
	}

	/**
	 * 비밀번호를 맞힌 비밀글을 이 세션에서 열어 둔다. 같은 세션에서는 상세·댓글·첨부 파일을 다시 묻지 않는다.
	 * @param request 요청 (로그인 세션이 있어야 한다)
	 * @param postId 비밀글 ID
	 */
	public static void unlockSecretPost(HttpServletRequest request, Long postId) {
		HttpSession session = request.getSession(false);
		if (session == null) {
			return;
		}
		Set<Long> unlocked = new HashSet<>(unlockedSecretPosts(session));
		unlocked.add(postId);
		// 세션 복제·직렬화에 대비해 바꾼 집합을 다시 넣는다. (속성 객체를 그 자리에서 고치지 않는다)
		session.setAttribute(UNLOCKED_SECRET_POSTS, unlocked);
	}

	/**
	 * 현재 요청의 세션에서 비밀글을 열어 두었는지 확인한다. 요청 밖(테스트, 배치)이나 세션이 없으면 false 다.
	 * @param postId 비밀글 ID
	 * @return 비밀번호를 맞혀 열어 둔 글이면 true
	 */
	public static boolean isSecretPostUnlocked(Long postId) {
		if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
			return false;
		}
		HttpSession session = attributes.getRequest().getSession(false);
		return session != null && unlockedSecretPosts(session).contains(postId);
	}

	@SuppressWarnings("unchecked")
	private static Set<Long> unlockedSecretPosts(HttpSession session) {
		try {
			return session.getAttribute(UNLOCKED_SECRET_POSTS) instanceof Set<?> set ? (Set<Long>)set : Set.of();
		} catch (IllegalStateException e) {
			// 이 요청 처리 중에 세션이 무효화된 경우
			return Set.of();
		}
	}
}
