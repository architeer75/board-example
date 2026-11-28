package com.example.board.domain;

import java.io.Serial;

import org.apache.commons.lang3.StringUtils;

import com.example.base.domain.BaseVo;
import com.fasterxml.jackson.annotation.JsonIgnore;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * MyInfoUpdateVo.java
 * @Description
 * <pre>
 *     개인정보 수정 요청 VO (로그인한 본인의 이메일, 주소, 비밀번호)
 *       - 사용자 ID 는 받지 않는다. 서버가 로그인 세션의 사용자 ID 로 채우므로 다른 사람의 정보는 바꿀 수 없다.
 *       - 주소 : 주소 검색으로 새 주소를 고른 경우에만 도로명주소관리번호(roadAddrMgtNo)를 보낸다.
 *         생략하면 우편번호·기본 주소는 그대로 두고 상세 주소만 바꾼다.
 *         (기존 회원의 주소에는 도로명주소관리번호가 저장되어 있지 않으므로 화면이 다시 보낼 수 없다)
 *       - 비밀번호 : 새 비밀번호(password)를 비우면 바꾸지 않는다. 바꿀 때는 회원 가입과 같은 규칙이고
 *         비밀번호 확인(passwordConfirm)과 같아야 하며, 현재 비밀번호(currentPassword)를 함께 보내야 한다.
 *         (로그인 상태로 둔 PC 를 다른 사람이 쓰거나 자동 로그인 쿠키를 탈취당해도 비밀번호는 못 바꾸게 하려는 것이다)
 *       - 수정자(UPDATED_BY)는 CommonColumnInterceptor 가 로그인 사용자 ID 로 채운다. (BaseVo)
 * </pre>
 * @Author iwlee
 * @Since 2026.11.25
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.25        iwlee               최초 생성
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * </pre>
 */
@Getter
@Setter
@NoArgsConstructor
@ToString(callSuper = true, exclude = {"currentPassword", "password", "passwordConfirm"})
@Schema(description = "개인정보 수정 요청 (로그인한 본인)")
public class MyInfoUpdateVo extends BaseVo {

	@Serial
	private static final long serialVersionUID = 2026112503L;

	/** 로그인 세션의 사용자 ID (서버가 채운다) */
	@JsonIgnore
	@Schema(hidden = true)
	private String userId;

	@NotBlank
	@Email
	@Size(max = 100, message = "{valid.size.max}")
	@Schema(description = "이메일", example = "happy_coder@example.com")
	private String email;

	/** 생략(null)하면 주소를 바꾸지 않는다. 빈 값이나 형식이 틀린 값은 주소를 다시 고르라고 안내한다. */
	@Pattern(regexp = "^[0-9]{26}$", message = "{valid.address.required}")
	@Schema(description = "새 주소의 도로명주소관리번호 (주소 검색 결과의 roadAddrMgtNo, 생략하면 주소를 바꾸지 않는다)",
		example = "11110119100006000000200000")
	private String roadAddrMgtNo;

	@Size(max = 100, message = "{valid.size.max}")
	@Schema(description = "상세 주소 (동·호수 등, 비우면 지운다)", example = "101동 1001호")
	private String addressDetail;

	@Schema(description = "현재 비밀번호 (새 비밀번호를 정할 때만 필요)", example = "1")
	private String currentPassword;

	/** null 이면 검사하지 않으므로 비밀번호를 바꾸지 않을 때는 생략하거나 비운다. (setPassword 가 빈 값을 null 로 바꾼다) */
	@Pattern(regexp = UserSignupVo.PASSWORD_PATTERN, message = "{valid.password.pattern}")
	@Schema(description = "새 비밀번호 (공백 없이 8~100자, 영문과 숫자 포함, 비우면 바꾸지 않는다)", example = "board1234")
	private String password;

	@Schema(description = "새 비밀번호 확인 (password 와 같아야 한다)", example = "board1234")
	private String passwordConfirm;

	/** 우편번호 (서버가 roadAddrMgtNo 로 채운다) */
	@JsonIgnore
	@Schema(hidden = true)
	private String zipcode;

	/** 기본 주소 = 도로명주소 (서버가 roadAddrMgtNo 로 채운다. null 이면 SQL 이 주소를 바꾸지 않는다) */
	@JsonIgnore
	@Schema(hidden = true)
	private String address;

	/**
	 * 이메일을 앞뒤 공백을 지워 넣는다.
	 * @param email 이메일
	 */
	public void setEmail(String email) {
		this.email = StringUtils.trim(email);
	}

	/**
	 * 상세 주소를 넣는다. 비우면 NULL 로 저장한다.
	 * @param addressDetail 상세 주소
	 */
	public void setAddressDetail(String addressDetail) {
		this.addressDetail = StringUtils.trimToNull(addressDetail);
	}

	/**
	 * 새 비밀번호를 넣는다. 비밀번호는 앞뒤 공백을 지우지 않고, 빈 값만 '바꾸지 않음(null)'으로 본다.
	 * @param password 새 비밀번호
	 */
	public void setPassword(String password) {
		this.password = StringUtils.isEmpty(password) ? null : password;
	}

	/**
	 * 새 비밀번호를 정하는지 알려 준다.
	 * @return 새 비밀번호가 있으면 true
	 */
	@JsonIgnore
	public boolean isPasswordChange() {
		return password != null;
	}
}
