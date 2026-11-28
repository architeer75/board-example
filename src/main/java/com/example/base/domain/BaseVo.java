package com.example.base.domain;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

/**
 * BaseVo.java
 * @Description
 * <pre>
 *     공통 컬럼(CREATED_AT, CREATED_BY, UPDATED_AT, UPDATED_BY)을 가진 테이블 VO 의 상위 클래스
 *       - CUD 쿼리의 파라미터가 이 클래스를 상속하면 CommonColumnInterceptor 가 실행 직전에
 *         createdBy, updatedBy 를 로그인 사용자 ID(UserSessionVo.userId)로 채운다.
 *         개발자는 값을 넣지 않고 SQL 에서 #{createdBy}, #{updatedBy} 만 쓴다.
 *           INSERT : CREATED_AT = NOW(), CREATED_BY = #{createdBy}
 *           UPDATE : UPDATED_AT = NOW(), UPDATED_BY = #{updatedBy}
 *       - 네 컬럼 모두 응답 전용이다. (요청 본문에 넣어도 무시하므로 등록자/수정자를 위조할 수 없다)
 * </pre>
 * @Author iwlee
 * @Since 2026.11.09
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.09        iwlee               최초 생성 (게시글/댓글/첨부 파일 VO 의 공통 컬럼을 모음)
 * 2026.11.12        iwlee               사용자 ID 를 로그인 ID(문자열)로 변경 (일련번호 USER_ID 제거)
 * </pre>
 */
@Getter
@Setter
@ToString
public abstract class BaseVo implements Serializable {

	@Serial
	private static final long serialVersionUID = -3197358273626410381L;

	@JsonProperty(access = JsonProperty.Access.READ_ONLY)
	@JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
	@Schema(description = "등록일시", accessMode = Schema.AccessMode.READ_ONLY)
	private LocalDateTime createdAt;

	@JsonProperty(access = JsonProperty.Access.READ_ONLY)
	@Schema(description = "등록자 ID (TB_BOARD_USER.USER_ID = 로그인 ID)", accessMode = Schema.AccessMode.READ_ONLY)
	private String createdBy;

	@JsonProperty(access = JsonProperty.Access.READ_ONLY)
	@JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
	@Schema(description = "수정일시", accessMode = Schema.AccessMode.READ_ONLY)
	private LocalDateTime updatedAt;

	@JsonProperty(access = JsonProperty.Access.READ_ONLY)
	@Schema(description = "수정자 ID (TB_BOARD_USER.USER_ID = 로그인 ID)", accessMode = Schema.AccessMode.READ_ONLY)
	private String updatedBy;
}
