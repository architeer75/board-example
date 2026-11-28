package com.example.board.domain;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * UserVo.java
 * @Description
 * <pre>
 *     회원 정보 조회 응답 VO (TB_BOARD_USER)
 *       - 다른 사용자도 볼 수 있는 정보만 담는다. (비밀번호, 로그인 이력은 넣지 않는다)
 *         사용자 ID 가 로그인 ID 이므로 로그인 ID 는 공개된다. (게시글·댓글의 createdBy 에도 들어 있다)
 *       - 주소는 본인과 관리자에게만 모두 보여 준다. 다른 사용자에게는 시도·시군구까지만 보여 주고
 *         우편번호·상세 주소는 비운다. (addressMasked = true, UserServiceImpl.getUser)
 * </pre>
 * @Author iwlee
 * @Since 2026.11.12
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.12        iwlee               최초 생성
 * 2026.11.12        iwlee               주소(우편번호, 기본 주소, 상세 주소) 추가
 * 2026.11.12        iwlee               사용자 ID 를 로그인 ID(문자열)로 변경 (일련번호 USER_ID 제거)
 * 2026.11.26        iwlee               사진 버전(photoVersion) 추가
 * </pre>
 */
@Getter
@Setter
@NoArgsConstructor
@ToString
@Schema(description = "회원 정보")
public class UserVo {

	@Schema(description = "사용자 ID = 로그인 ID (TB_BOARD_USER.USER_ID)")
	private String userId;

	@Schema(description = "사용자 이름 (화면에 표시하는 닉네임)")
	private String userName;

	@Schema(description = "이메일")
	private String email;

	@Schema(description = "권한 (USER: 일반, ADMIN: 관리자)")
	private String userRole;

	@Schema(description = "상태 (ACTIVE: 정상, LOCKED: 잠김, WITHDRAWN: 탈퇴)")
	private String userStatus;

	@Schema(description = "우편번호 (본인·관리자만)")
	private String zipcode;

	@Schema(description = "기본 주소 (도로명주소, 다른 사용자에게는 시도·시군구까지만)")
	private String address;

	@Schema(description = "상세 주소 (본인·관리자만)")
	private String addressDetail;

	@Schema(description = "주소 일부만 보여 주는지 (다른 사용자의 회원 정보)")
	private boolean addressMasked;

	@JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
	@Schema(description = "가입일시 (TB_BOARD_USER.CREATED_AT)")
	private LocalDateTime createdAt;

	/** 사진 BLOB 은 담지 않는다. 사진은 GET /users/{userId}/photo 로 따로 받는다. (목록·상세 조회가 가벼워진다) */
	@Schema(description = "사진 버전 (마지막 수정 시각, 초). 사진 주소에 ?v= 로 붙여 바뀐 사진을 브라우저 캐시 대신 새로 받게 한다.")
	private long photoVersion;
}
