package com.example.base.service;

import com.example.base.domain.LoginRequestVo;
import com.example.base.domain.UserSessionVo;

/**
 * AuthService.java
 * @Description
 * <pre>
 *     로그인 서비스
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
 * 2026.12.01        iwlee               LoginVo → LoginRequestVo 이름 변경
 * </pre>
 */
public interface AuthService {

	/**
	 * 로그인 ID / 비밀번호를 검증하고 세션에 보관할 UserSessionVo 를 만든다.
	 * (HttpSession 저장은 웹 계층인 AuthController 가 한다)
	 *
	 * @param loginRequestVo 로그인 요청
	 * @param clientIp 클라이언트 IP
	 * @return 로그인 사용자 세션
	 */
	UserSessionVo login(LoginRequestVo loginRequestVo, String clientIp);

	/**
	 * 관리자 로그인(어드민). login 과 같이 검증한 뒤 관리자(USER_ROLE = ADMIN)가 아니면 403 ADMIN_ONLY 로 거절한다.
	 *
	 * @param loginRequestVo 로그인 요청
	 * @param clientIp 클라이언트 IP
	 * @return 관리자 로그인 세션
	 */
	UserSessionVo adminLogin(LoginRequestVo loginRequestVo, String clientIp);
}
