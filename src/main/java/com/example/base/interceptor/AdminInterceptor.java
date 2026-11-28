package com.example.base.interceptor;

import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import com.example.base.domain.UserSessionVo;
import com.example.base.exception.BusinessException;
import com.example.base.exception.ErrorCode;
import com.example.base.utils.SessionUtils;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * AdminInterceptor.java
 * @Description
 * <pre>
 *     어드민 API(/api/admin/**) 권한 검사 (WebConfig 에서 등록)
 *       - 로그인 세션은 Spring Security 가 먼저 검사한다. (없으면 401 LOGIN_REQUIRED / SESSION_EXPIRED)
 *       - 로그인 사용자가 관리자(USER_ROLE = ADMIN)가 아니면 403 ADMIN_ONLY 로 거절한다.
 *       - 관리자라도 자동 로그인 세션이면 403 ADMIN_REAUTH_REQUIRED 로 거절한다. (관리자 로그인으로 비밀번호를 다시 확인)
 *         preHandle 에서 던진 예외도 ExceptionAdvice 가 ApiErrorResponse 로 바꾼다.
 *       - 권한은 로그인 시점의 값이다. DB 에서 권한을 바꾸면 다시 로그인해야 반영된다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.25
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.25        iwlee               최초 생성
 * 2026.11.25        iwlee               자동 로그인 세션은 관리자 로그인(재인증) 요구
 * </pre>
 */
@Component
public class AdminInterceptor implements HandlerInterceptor {

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		// CORS 사전 요청(OPTIONS)은 인증 정보 없이 오므로 검사하지 않는다.
		if (CorsUtils.isPreFlightRequest(request)) {
			return true;
		}
		if (SessionUtils.getUserSession().filter(UserSessionVo::isAdminRole).map(UserSessionVo::isAutoLogin)
			.orElse(false)) {
			throw new BusinessException(ErrorCode.ADMIN_REAUTH_REQUIRED);
		}
		if (!SessionUtils.isAdmin()) {
			throw new BusinessException(ErrorCode.ADMIN_ONLY);
		}
		return true;
	}
}
