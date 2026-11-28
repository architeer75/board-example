package com.example.base.interceptor;

import java.util.Optional;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import com.example.base.domain.UserSessionVo;
import com.example.base.utils.SessionUtils;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;

/**
 * HttpInterceptor.java
 * @Description
 * <pre>
 *     API 요청/응답 로깅 인터셉터
 *       - API 한 건마다 요청 블록(컨트롤러 진입 전)과 응답 블록(응답 완료 후)을 남긴다.
 *           [API Request] &gt;&gt;&gt;&gt;&gt; POST /api/board/v1/posts
 *             * Screen ID       : BOARD-POST-FORM      (요청 헤더 X-Screen-Id 가 있을 때만)
 *             * User ID         : 1 (system)           (로그인 전이면 -)
 *             * User IP         : 0:0:0:0:0:0:0:1
 *           [API Response] &lt;&lt;&lt;&lt; POST /api/board/v1/posts
 *             * ... (위와 같음)
 *             * Response Status : 201 CREATED
 *             * Lapse Time (ms) : 47
 *       - 줄마다 Trace ID(TraceIdFilter, MDC)가 찍히므로 동시 요청의 로그가 섞여도 요청 단위로 묶어 볼 수 있다.
 *
 *     이전 프로젝트(zipcode) 방식과 다른 점
 *       - 응답 로그를 postHandle 이 아니라 afterCompletion 에서 남긴다.
 *         postHandle 은 컨트롤러가 예외를 던지면 호출되지 않아 오류 응답(404, 409 등)이 기록되지 않는다.
 *         afterCompletion 은 항상 호출되며 ExceptionAdvice 가 정한 최종 상태 코드를 볼 수 있다.
 *       - 로그인 전(로그인 API 등)에도 예외 없이 User ID 를 - 로 남긴다.
 *         로그인 API 의 응답 로그에는 방금 로그인한 사용자를 남긴다.
 *       - User IP 는 세션에 저장된 로그인 시점 IP 가 아니라 이 요청의 IP 다.
 *       - 화면 ID 는 별도 MDC 필터 없이 요청 헤더 X-Screen-Id 를 직접 읽는다. 로그에 그대로 찍히므로
 *         영문/숫자/._- 50자 이내만 받는다. (줄바꿈 등 로그 위조 방지)
 * </pre>
 * @Author iwlee
 * @Since 2026.11.02
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.02        iwlee               최초 생성
 * 2026.11.09        iwlee               요청/응답 블록 로그 (화면 ID, 사용자 ID/IP, 응답 상태, 소요 시간)
 * 2026.11.12        iwlee               사용자 ID 를 로그인 ID(문자열)로 변경 (일련번호 USER_ID 제거)
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * </pre>
 */
@Slf4j
@Component
public class HttpInterceptor implements HandlerInterceptor {

	/** 화면 ID 요청 헤더 (화면에서 보낸다. 없으면 로그에서 생략) */
	public static final String SCREEN_ID_HEADER = "X-Screen-Id";

	private static final String START_TIME = HttpInterceptor.class.getName() + ".START_TIME";
	private static final Pattern VALID_SCREEN_ID = Pattern.compile("^[A-Za-z0-9._-]{1,50}$");
	private static final String NONE = "-";

	/**
	 * Controller 메서드 진입 전.
	 * @param request 요청
	 * @param response 응답
	 * @param handler 요청을 처리할 핸들러
	 * @return 항상 true (요청을 계속 처리한다)
	 */
	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		request.setAttribute(START_TIME, System.currentTimeMillis());

		log.info("[API Request] >>>>> {} {}", request.getMethod(), request.getRequestURI());
		logCommon(request);
		return true;
	}

	/**
	 * 응답 완료 후 (예외로 끝난 요청도 호출된다).
	 * @param request 요청
	 * @param response 응답
	 * @param handler 요청을 처리한 핸들러
	 * @param ex 처리 중 난 예외 (없으면 null)
	 */
	@Override
	public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
		Object handler, Exception ex) {
		Object startTime = request.getAttribute(START_TIME);
		long lapseTime = startTime instanceof Long start ? System.currentTimeMillis() - start : -1;

		log.info("[API Response] <<<< {} {}", request.getMethod(), request.getRequestURI());
		logCommon(request);
		log.info("  * Response Status : {}", statusText(response.getStatus()));
		log.info("  * Lapse Time (ms) : {}", lapseTime);
		if (ex != null) {
			// ExceptionAdvice 가 처리하지 못하고 올라온 예외 (보통은 null)
			log.info("  * Exception       : {}", ex.toString());
		}
	}

	private void logCommon(HttpServletRequest request) {
		String screenId = screenId(request);
		if (screenId != null) {
			log.info("  * Screen ID       : {}", screenId);
		}
		log.info("  * User ID         : {}", userSession(request)
			.map(UserSessionVo::getUserId)
			.orElse(NONE));
		log.info("  * User IP         : {}", request.getRemoteAddr());
	}

	private String screenId(HttpServletRequest request) {
		String value = request.getHeader(SCREEN_ID_HEADER);
		if (value == null || value.isBlank()) {
			return null;
		}
		return VALID_SCREEN_ID.matcher(value).matches() ? value : "(invalid)";
	}

	/**
	 * 로그인 사용자. 보통은 이 요청의 인증 정보(SecurityContext)에서 꺼내고,
	 * 로그인 API 처럼 요청 처리 중에 세션이 만들어진 경우에는 세션에서 꺼낸다.
	 */
	private Optional<UserSessionVo> userSession(HttpServletRequest request) {
		Optional<UserSessionVo> current = SessionUtils.getUserSession();
		if (current.isPresent()) {
			return current;
		}
		HttpSession session = request.getSession(false);
		if (session == null) {
			return Optional.empty();
		}
		try {
			return session.getAttribute(UserSessionVo.SESSION_KEY) instanceof UserSessionVo user
				? Optional.of(user) : Optional.empty();
		} catch (IllegalStateException e) {
			// 로그아웃 등으로 이 요청 중에 세션이 무효화된 경우
			return Optional.empty();
		}
	}

	private static String statusText(int status) {
		HttpStatus httpStatus = HttpStatus.resolve(status);
		return httpStatus == null ? String.valueOf(status) : httpStatus.toString();
	}
}
