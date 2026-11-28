package com.example.board.domain;

import org.apache.commons.lang3.StringUtils;

import com.fasterxml.jackson.annotation.JsonIgnore;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * UserSignupVo.java
 * @Description
 * <pre>
 *     회원 가입 요청 VO (TB_BOARD_USER INSERT 파라미터)
 *       - 사용자 ID(= 로그인 ID), 사용자 이름, 이메일은 앞뒤 공백을 지우고 검증한다. (비밀번호는 그대로)
 *       - 비밀번호 확인(passwordConfirm)이 비밀번호와 다르면 400 PASSWORD_CONFIRM_MISMATCH
 *       - 주소는 검색 팝업에서 고른 도로명주소관리번호(roadAddrMgtNo)와 상세 주소만 받는다.
 *         우편번호와 기본 주소는 서버가 TB_ZIPCODE 에서 찾아 채우므로 화면에서 바꿀 수 없다.
 *       - 가입은 항상 일반 사용자(USER), 정상(ACTIVE) 상태다. userRole 에 ADMIN 을 넣으면 403 SIGNUP_ADMIN_NOT_ALLOWED
 *       - 로그인 세션 없이 등록하므로 BaseVo 를 상속하지 않는다. (CREATED_BY 는 SQL 에서 본인 USER_ID 로 넣는다)
 *       - 사진은 multipart 가입(폼 필드 + 파트 photo)에서만 받는다. 서버가 검증한 파일 내용이나 기본 사진을 photo 에 채운다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.12
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.12        iwlee               최초 생성
 * 2026.11.12        iwlee               비밀번호 확인(passwordConfirm) 추가
 * 2026.11.12        iwlee               주소(도로명주소관리번호, 상세 주소) 추가
 * 2026.11.12        iwlee               사용자 ID 를 로그인 ID(문자열)로 변경 (일련번호 USER_ID 제거)
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * 2026.11.26        iwlee               사진(photo, BLOB) 추가
 * </pre>
 */
@Getter
@Setter
@NoArgsConstructor
@ToString(exclude = {"password", "passwordConfirm", "photo"})
@Schema(description = "회원 가입 요청")
public class UserSignupVo {

	/** 사용자 ID(= 로그인 ID) 규칙 : 영문 소문자로 시작, 영문 소문자/숫자/._ , 4~20자 */
	public static final String USER_ID_PATTERN = "^[a-z][a-z0-9._]{3,19}$";
	/** 비밀번호 규칙 : 공백 없이 8~100자, 영문과 숫자를 각각 1자 이상 */
	public static final String PASSWORD_PATTERN = "^(?=.*[A-Za-z])(?=.*[0-9])\\S{8,100}$";

	@NotBlank
	@Pattern(regexp = USER_ID_PATTERN, message = "{valid.userId.pattern}")
	@Schema(description = "사용자 ID = 로그인 ID (영문 소문자로 시작, 영문 소문자/숫자/._ 4~20자)", example = "happy_coder")
	private String userId;

	@NotBlank
	@Pattern(regexp = PASSWORD_PATTERN, message = "{valid.password.pattern}")
	@Schema(description = "비밀번호 (공백 없이 8~100자, 영문과 숫자 포함)", example = "board1234")
	private String password;

	@NotBlank
	@Schema(description = "비밀번호 확인 (password 와 같아야 한다)", example = "board1234")
	private String passwordConfirm;

	@NotBlank
	@Size(min = 2, max = 50)
	@Schema(description = "사용자 이름 (화면에 표시하는 닉네임, 2~50자)", example = "행복한코더")
	private String userName;

	@NotBlank
	@Email
	@Size(max = 100, message = "{valid.size.max}")
	@Schema(description = "이메일", example = "happy_coder@example.com")
	private String email;

	/** null 이면 @NotNull, 빈 값이거나 형식이 틀리면 @Pattern 하나만 실패한다. (같은 안내가 두 번 나오지 않도록) */
	@NotNull(message = "{valid.address.required}")
	@Pattern(regexp = "^[0-9]{26}$", message = "{valid.address.required}")
	@Schema(description = "도로명주소관리번호 (주소 검색 03-01 결과의 roadAddrMgtNo)",
		example = "11110119100006000000200000")
	private String roadAddrMgtNo;

	@Size(max = 100, message = "{valid.size.max}")
	@Schema(description = "상세 주소 (동·호수 등, 선택)", example = "101동 1001호")
	private String addressDetail;

	/** 우편번호 (서버가 roadAddrMgtNo 로 채운다) */
	@JsonIgnore
	@Schema(hidden = true)
	private String zipcode;

	/** 기본 주소 = 도로명주소 (서버가 roadAddrMgtNo 로 채운다) */
	@JsonIgnore
	@Schema(hidden = true)
	private String address;

	/**
	 * 사진 (TB_BOARD_USER.PHOTO, MEDIUMBLOB). 서버가 올린 파일이나 기본 사진으로 채운다.
	 * byte[] 는 MyBatis 의 ByteArrayTypeHandler(PreparedStatement.setBytes)로 BLOB 에 들어간다.
	 */
	@JsonIgnore
	@Schema(hidden = true)
	private byte[] photo;

	/** 생략하거나 USER 만 가능하다. ADMIN 은 가입할 수 없다. */
	@Pattern(regexp = "USER|ADMIN")
	@Schema(description = "권한 (생략 시 USER, ADMIN 은 가입 불가)", example = "USER", allowableValues = {"USER", "ADMIN"})
	private String userRole;

	/**
	 * 사용자 ID 를 앞뒤 공백을 지워 넣는다.
	 * @param userId 사용자 ID (= 로그인 ID)
	 */
	public void setUserId(String userId) {
		this.userId = StringUtils.trim(userId);
	}

	/**
	 * 사용자 이름을 앞뒤 공백을 지워 넣는다.
	 * @param userName 사용자 이름
	 */
	public void setUserName(String userName) {
		this.userName = StringUtils.trim(userName);
	}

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
}
