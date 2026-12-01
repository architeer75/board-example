package com.example.base.domain;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

import org.apache.commons.lang3.StringUtils;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * UserSessionVo.java
 * @Description
 * <pre>
 *     로그인 사용자 세션 VO
 *       - 로그인에 성공하면 이 객체 하나를 HttpSession 의 {@link #SESSION_KEY} 속성으로 보관한다.
 *         (세션에 사용자 정보를 낱개 속성으로 흩어 두지 않는다.)
 *       - 요청마다 UserSessionSecurityContextRepository 가 이 객체를 Spring Security 인증 주체(principal)로 올린다.
 *         컨트롤러 : @AuthenticationPrincipal UserSessionVo / 그 밖의 계층 : SessionUtils.getUserSession()
 *       - CUD 쿼리의 공통 컬럼(CREATED_BY, UPDATED_BY)은 CommonColumnInterceptor 가 이 객체의 userId 로 채운다.
 *       - 세션 직렬화(세션 저장소 교체, 서버 재기동 시 세션 유지)를 위해 Serializable 이다.
 *       - 인증 주체이므로 클래스 전체에 {@code @Setter} 를 두지 않는다. 권한(userRole)·자동 로그인 여부(autoLogin)를
 *         어디서든 바꿀 수 있으면 코드 실수 하나로 권한 상승이 생긴다. 값은 로그인할 때 빌더로만 정하고,
 *         로그인 중에 바뀌는 이메일(개인정보 수정)만 setter 를 연다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.28
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.28        iwlee               최초 생성
 * 2026.12.01        iwlee               클래스 @Setter 제거 (이메일만 허용), 기본 생성자를 protected 로 제한
 * </pre>
 */
@Getter
@ToString
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Schema(description = "로그인 사용자 세션")
public class UserSessionVo implements Serializable {

	@Serial
	private static final long serialVersionUID = 2026112501L;

	/** HttpSession 속성 이름 */
	public static final String SESSION_KEY = "USER_SESSION";

	/** 관리자 권한 (TB_BOARD_USER.USER_ROLE) */
	public static final String ROLE_ADMIN = "ADMIN";

	@Schema(description = "사용자 ID = 로그인 ID (TB_BOARD_USER.USER_ID, 공통 컬럼 CREATED_BY/UPDATED_BY 에 들어가는 값)")
	private String userId;

	@Schema(description = "사용자명 (화면에 표시하는 닉네임)")
	private String userName;

	/** 개인정보 수정에서 바꾼 이메일을 세션에도 반영한다. (UserController.updateMyInfo) */
	@Setter
	@Schema(description = "이메일")
	private String email;

	@Schema(description = "권한 (USER: 일반, ADMIN: 관리자)")
	private String userRole;

	@Schema(description = "로그인한 클라이언트 IP")
	private String userIp;

	@JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
	@Schema(description = "로그인 일시")
	private LocalDateTime loginAt;

	@Schema(description = "자동 로그인(로그인 상태 유지 쿠키)으로 만든 세션인지. 이 세션에서는 관리자 권한을 쓸 수 없다. (관리자 로그인 필요)")
	private boolean autoLogin;

	/**
	 * 로그인 세션 정보를 만든다. (Lombok {@code @Builder} 로 쓴다)
	 * @param userId 사용자 ID (= 로그인 ID)
	 * @param userName 사용자 이름
	 * @param email 이메일
	 * @param userRole 권한 (USER, ADMIN)
	 * @param userIp 로그인한 클라이언트 IP
	 * @param loginAt 로그인 일시
	 * @param autoLogin 자동 로그인으로 만든 세션인지
	 */
	@Builder
	public UserSessionVo(String userId, String userName, String email,
		String userRole, String userIp, LocalDateTime loginAt, boolean autoLogin) {
		this.userId = userId;
		this.userName = userName;
		this.email = email;
		this.userRole = userRole;
		this.userIp = userIp;
		this.loginAt = loginAt;
		this.autoLogin = autoLogin;
	}

	/**
	 * 관리자(USER_ROLE = ADMIN) 계정인지 알려 준다.
	 * 로그인 시점의 권한이며, DB 에서 권한을 바꾸면 다시 로그인해야 반영된다.
	 * @return 관리자 계정이면 true
	 */
	@JsonIgnore
	public boolean isAdminRole() {
		return ROLE_ADMIN.equals(userRole);
	}

	/**
	 * 관리자 권한을 쓸 수 있는지 알려 준다. 관리자 계정이라도 자동 로그인 세션이면 false 다.
	 * 자동 로그인 쿠키를 탈취당해도 관리자 기능은 쓸 수 없도록, 관리자 로그인으로 비밀번호를 다시 확인하게 한다.
	 * @return 관리자 계정이고 자동 로그인 세션이 아니면 true
	 */
	@JsonIgnore
	public boolean isAdmin() {
		return isAdminRole() && !autoLogin;
	}

	/**
	 * 세션 객체로서 필요한 값을 갖췄는지 확인한다.
	 * @return 사용자 ID 가 있으면 true
	 */
	public boolean validate() {
		return StringUtils.isNotBlank(userId);
	}
}
