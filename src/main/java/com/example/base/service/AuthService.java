package com.example.base.service;

import com.example.base.domain.LoginVo;
import com.example.base.domain.UserSessionVo;

/**
 * AuthService.java
 * @Description
 * <pre>
 *     로그인 서비스
 * </pre>
 * @Author iwlee
 * @Since 2026.11.09
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.09        iwlee               최초 생성
 * 2026.11.09        iwlee               com.example.auth 패키지를 com.example.base 로 통합
 * 2026.11.25        iwlee               관리자 로그인(어드민) 추가
 * </pre>
 */
public interface AuthService {

	/**
	 * 로그인 ID / 비밀번호를 검증하고 세션에 보관할 UserSessionVo 를 만든다.
	 * (HttpSession 저장은 웹 계층인 AuthController 가 한다)
	 *
	 * @param login    로그인 요청
	 * @param clientIp 클라이언트 IP
	 * @return 로그인 사용자 세션
	 */
	UserSessionVo login(LoginVo login, String clientIp);

	/**
	 * 관리자 로그인(어드민). login 과 같이 검증한 뒤 관리자(USER_ROLE = ADMIN)가 아니면 403 ADMIN_ONLY 로 거절한다.
	 *
	 * @param login    로그인 요청
	 * @param clientIp 클라이언트 IP
	 * @return 관리자 로그인 세션
	 */
	UserSessionVo adminLogin(LoginVo login, String clientIp);
}
