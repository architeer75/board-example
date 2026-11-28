package com.example.board.domain;

import java.io.Serial;
import java.time.LocalDateTime;

import com.example.base.domain.BaseVo;
import com.fasterxml.jackson.annotation.JsonFormat;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * AdminVo.java
 * @Description
 * <pre>
 *     [어드민] 사용자 정보 VO (TB_BOARD_USER)
 *       - 관리자에게만 보여 주는 값(로그인 실패 횟수, 마지막 로그인, 주소 전체, 등록·수정 이력)을 담는다.
 *       - 비밀번호(해시)는 담지 않는다.
 *       - 게시글 수·댓글 수는 삭제되지 않은 게시글(DELETED_YN = 'N') 기준이다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.25
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.25        iwlee               최초 생성
 * 2026.11.26        iwlee               사진 버전(photoVersion) 추가
 * </pre>
 */
@Getter
@Setter
@NoArgsConstructor
@ToString(callSuper = true)
@Schema(description = "[어드민] 사용자 정보")
public class AdminVo extends BaseVo {

	@Serial
	private static final long serialVersionUID = 2026112501L;

	@Schema(description = "사용자 ID = 로그인 ID (TB_BOARD_USER.USER_ID)")
	private String userId;

	@Schema(description = "사용자 이름 (화면에 표시하는 닉네임)")
	private String userName;

	@Schema(description = "이메일")
	private String email;

	@Schema(description = "우편번호")
	private String zipcode;

	@Schema(description = "기본 주소 (도로명주소)")
	private String address;

	@Schema(description = "상세 주소")
	private String addressDetail;

	@Schema(description = "권한 (USER: 일반, ADMIN: 관리자)")
	private String userRole;

	@Schema(description = "상태 (ACTIVE: 정상, LOCKED: 잠김, WITHDRAWN: 탈퇴)")
	private String userStatus;

	@Schema(description = "연속 로그인 실패 횟수 (board.auth.max-login-fail 에 이르면 잠긴다)")
	private int loginFailCnt;

	@JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
	@Schema(description = "마지막 로그인 일시")
	private LocalDateTime lastLoginAt;

	@JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
	@Schema(description = "비밀번호 변경 일시")
	private LocalDateTime passwordChangedAt;

	@Schema(description = "작성한 게시글 수 (삭제된 게시글 제외)")
	private long postCnt;

	@Schema(description = "작성한 댓글 수 (삭제된 게시글의 댓글 제외)")
	private long commentCnt;

	@Schema(description = "사진 버전 (마지막 수정 시각, 초). 사진 주소에 ?v= 로 붙인다. (UserVo.photoVersion 과 같다)")
	private long photoVersion;
}
