package com.example.base.service;

import java.time.Duration;
import java.util.Optional;

import com.example.base.domain.UserSessionVo;

/**
 * LoginTokenService.java
 * @Description
 * <pre>
 *     자동 로그인(로그인 상태 유지) 토큰 서비스
 *       - 쿠키 값은 "series:토큰" (둘 다 32바이트 무작위 값, Base64URL). DB 에는 토큰의 SHA-256 해시만 저장한다.
 *       - 자동 로그인할 때마다 토큰을 바꾸고 유지 기간을 다시 늘린다. (board.auth.remember-me-days)
 *       - 쿠키를 읽고 쓰는 일은 RememberMeCookies, 요청마다 자동 로그인을 시도하는 일은 RememberMeFilter 가 한다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.25
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.25        iwlee               최초 생성
 * 2026.11.25        iwlee               사용자의 모든 토큰 폐기(revokeAll) 추가 (비밀번호 변경)
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * </pre>
 */
public interface LoginTokenService {

	/**
	 * 자동 로그인 결과
	 *
	 * @param userSession 새로 만들 로그인 세션 (autoLogin = true)
	 * @param cookieValue 바뀐 쿠키 값. 직전 토큰으로 들어온 동시 요청이면 null (쿠키를 다시 내려 주지 않는다)
	 */
	record AutoLogin(UserSessionVo userSession, String cookieValue) {
	}

	/**
	 * 자동 로그인을 쓰는지 알려 준다.
	 * @return {@code board.auth.remember-me-days} 가 0 보다 크면 true
	 */
	boolean isEnabled();

	/**
	 * 자동 로그인 쿠키와 토큰의 유지 기간을 알려 준다.
	 * @return 유지 기간 ({@code board.auth.remember-me-days} 일)
	 */
	Duration validity();

	/**
	 * 토큰을 새로 발급하고 쿠키 값을 돌려준다. 그 사용자의 만료된 토큰은 정리한다.
	 * @param userId 사용자 ID
	 * @param clientIp 클라이언트 IP
	 * @param userAgent 브라우저 정보 (User-Agent)
	 * @return 쿠키 값 ({@code 시리즈:토큰})
	 */
	String issue(String userId, String clientIp, String userAgent);

	/**
	 * 쿠키 값으로 자동 로그인 세션 정보를 만든다.
	 * 쿠키가 쓸모없으면(없는·만료·복제 의심·계정 비정상) empty 이며, 호출한 쪽은 쿠키를 지워야 한다.
	 * @param cookieValue 쿠키 값 ({@code 시리즈:토큰})
	 * @param clientIp 클라이언트 IP
	 * @param userAgent 브라우저 정보 (User-Agent)
	 * @return 자동 로그인 결과 (세션 정보와 바뀐 쿠키 값), 실패하면 empty
	 */
	Optional<AutoLogin> autoLogin(String cookieValue, String clientIp, String userAgent);

	/**
	 * 쿠키의 토큰을 지운다. (로그아웃, 로그인 상태 유지를 고르지 않은 로그인)
	 * @param cookieValue 쿠키 값 ({@code 시리즈:토큰}, 형식이 틀리면 아무것도 하지 않는다)
	 */
	void revoke(String cookieValue);

	/**
	 * 사용자의 모든 토큰을 지운다. (비밀번호 변경 : 다른 기기·브라우저의 자동 로그인도 끊는다)
	 * @param userId 사용자 ID
	 */
	void revokeAll(String userId);

	/**
	 * 쿠키의 토큰이 다른 사용자 것이면 지운다. (관리자 로그인)
	 * @param cookieValue 쿠키 값 ({@code 시리즈:토큰})
	 * @param userId 지금 로그인한 사용자 ID
	 * @return 지웠거나 쓸모없는 쿠키면 true (호출한 쪽은 쿠키를 지워야 한다), 같은 사용자 것이면 false
	 */
	boolean revokeUnlessOwner(String cookieValue, String userId);
}
