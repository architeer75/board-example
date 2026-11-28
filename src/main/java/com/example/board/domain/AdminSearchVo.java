package com.example.board.domain;

import org.apache.commons.lang3.StringUtils;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * AdminSearchVo.java
 * @Description
 * <pre>
 *     [어드민] 사용자 목록 검색 조건 VO
 *       - 빈 값("")으로 보낸 조건은 조건 없음으로 본다. (getter 가 null 로 돌려준다)
 *       - 정렬은 가입일 내림차순(최근 가입 먼저), 같으면 사용자 ID 순으로 고정한다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.25
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.25        iwlee               최초 생성
 * 2026.11.25        iwlee               기본 페이지 크기 15 (화면 선택지 15, 30, 50, 100)
 * 2026.11.25        iwlee               검색어(searchType + keyword)를 아이디·사용자 이름·이메일 개별 조건으로 변경
 * 2026.11.25        iwlee               정렬 조건(sort/order) 추가 (목록 헤더를 눌러 정렬)
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * </pre>
 */
@Getter
@Setter
@NoArgsConstructor
@Schema(description = "[어드민] 사용자 목록 검색 조건")
public class AdminSearchVo {

	/** 검색 조건 패널의 아이디·사용자 이름·이메일은 각각 부분 일치이며, 여러 개를 넣으면 모두 맞는 사용자를 찾는다. (AND) */
	@Size(max = 30, message = "{valid.size.max}")
	@Schema(description = "아이디 (부분 일치, 대소문자 구분 없음)", example = "bear")
	private String userId;

	@Size(max = 50, message = "{valid.size.max}")
	@Schema(description = "사용자 이름 (부분 일치)", example = "곰돌이")
	private String userName;

	@Size(max = 100, message = "{valid.size.max}")
	@Schema(description = "이메일 (부분 일치)", example = "gmail.com")
	private String email;

	@Pattern(regexp = "^(USER|ADMIN)?$")
	@Schema(description = "권한 (USER | ADMIN, 생략 시 전체)")
	private String userRole;

	@Pattern(regexp = "^(ACTIVE|LOCKED|WITHDRAWN)?$")
	@Schema(description = "상태 (ACTIVE | LOCKED | WITHDRAWN, 생략 시 전체)")
	private String userStatus;

	/** 기본 정렬 : 가입일 내림차순 (최근 가입 먼저). 화면 AdminUserListPage 의 DEFAULT_SORT / DEFAULT_ORDER 와 같다. */
	public static final String DEFAULT_SORT = "createdAt";
	public static final String DEFAULT_ORDER = "desc";

	/** 정렬 컬럼 (목록 표의 헤더). 생략하거나 비우면 가입일 */
	@Pattern(regexp = "^(userId|userName|email|userRole|userStatus|loginFailCnt|postCnt|lastLoginAt|createdAt)?$")
	@Schema(description = "정렬 컬럼 (userId | userName | email | userRole | userStatus | loginFailCnt | postCnt | "
		+ "lastLoginAt | createdAt, 생략 시 createdAt)", example = "createdAt")
	private String sort = DEFAULT_SORT;

	/** 정렬 방향 : asc | desc (생략하거나 비우면 내림차순) */
	@Pattern(regexp = "^(asc|desc)?$")
	@Schema(description = "정렬 방향 (asc | desc, 생략 시 desc)", example = "desc")
	private String order = DEFAULT_ORDER;

	@Min(1)
	@Max(100000)
	private int page = 1;

	/** 페이지 크기. 기본값·최댓값은 화면 AdminUserListPage 의 PAGE_SIZE_OPTIONS 와 맞춘다. */
	@Min(1)
	@Max(100)
	private int size = 15;

	/**
	 * 아이디 검색어를 돌려준다. 비우거나 공백만 넣으면 조건에서 뺀다. (아래 검색어 getter 모두 같다)
	 * @return 앞뒤 공백을 지운 아이디 검색어, 비었으면 null
	 */
	public String getUserId() {
		return StringUtils.trimToNull(userId);
	}

	/**
	 * 사용자 이름 검색어를 돌려준다.
	 * @return 앞뒤 공백을 지운 사용자 이름 검색어, 비었으면 null
	 */
	public String getUserName() {
		return StringUtils.trimToNull(userName);
	}

	/**
	 * 이메일 검색어를 돌려준다.
	 * @return 앞뒤 공백을 지운 이메일 검색어, 비었으면 null
	 */
	public String getEmail() {
		return StringUtils.trimToNull(email);
	}

	/**
	 * 정렬 컬럼을 돌려준다. {@code sort=} 처럼 빈 값으로 보내도 기본 정렬을 쓴다.
	 * @return 정렬 컬럼 (비었으면 기본값)
	 */
	public String getSort() {
		return StringUtils.isBlank(sort) ? DEFAULT_SORT : sort;
	}

	/**
	 * 정렬 방향을 돌려준다. 빈 값이면 기본 방향을 쓴다.
	 * @return 정렬 방향 (asc | desc)
	 */
	public String getOrder() {
		return StringUtils.isBlank(order) ? DEFAULT_ORDER : order;
	}

	/**
	 * 권한 조건을 돌려준다.
	 * @return 권한 (USER | ADMIN), 비었으면 null (조건 없음)
	 */
	public String getUserRole() {
		return StringUtils.trimToNull(userRole);
	}

	/**
	 * 상태 조건을 돌려준다.
	 * @return 상태 (ACTIVE | LOCKED | WITHDRAWN), 비었으면 null (조건 없음)
	 */
	public String getUserStatus() {
		return StringUtils.trimToNull(userStatus);
	}

	/**
	 * 페이지의 시작 위치를 계산한다. (SQL LIMIT 의 OFFSET)
	 * @return (page - 1) * size
	 */
	public int getOffset() {
		return (page - 1) * size;
	}
}
