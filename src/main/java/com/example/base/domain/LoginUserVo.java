package com.example.base.domain;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * LoginUserVo.java
 * @Description
 * <pre>
 *     로그인 검증용 사용자 정보 (TB_BOARD_USER). 서버 내부에서만 쓰며 응답하지 않는다.
 *     로그인에 성공하면 이 값으로 UserSessionVo 를 만든다.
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
 * 2026.11.12        iwlee               사용자 ID 를 로그인 ID(문자열)로 변경 (일련번호 USER_ID 제거)
 * </pre>
 */
@Getter
@Setter
@NoArgsConstructor
@ToString(exclude = "password")
public class LoginUserVo {

	public static final String STATUS_ACTIVE = "ACTIVE";

	/** 사용자 ID = 로그인 ID (DB 에 저장된 대소문자 그대로) */
	private String userId;
	/** 비밀번호 해시 ({bcrypt}...) */
	private String password;
	private String userName;
	private String email;
	private String userRole;
	/** ACTIVE: 정상, LOCKED: 잠김, WITHDRAWN: 탈퇴 */
	private String userStatus;
	private Integer loginFailCnt;
}
