package com.example.board.domain;

import org.apache.commons.lang3.StringUtils;

import com.fasterxml.jackson.annotation.JsonIgnore;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * BoardSearchVo.java
 * @Description
 * <pre>
 *     게시글 목록 검색 조건 VO
 * </pre>
 * @Author iwlee
 * @Since 2026.11.28
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.28        iwlee               최초 생성
 * 2026.12.01        iwlee               viewerId·viewerAdmin 의 setter 제거, applyViewer 로만 설정 (요청 파라미터 바인딩 차단)
 * </pre>
 */
@Getter
@Setter
@NoArgsConstructor
public class BoardSearchVo {

	/** title | content | titleContent | writer (생략 시 제목+내용) */
	@Pattern(regexp = "^(title|content|titleContent|writer)?$")
	private String searchType;

	@Size(max = 100, message = "{valid.size.max}")
	private String keyword;

	@Min(1)
	@Max(100000)
	private int page = 1;

	/** 페이지 크기. 기본값·최댓값은 화면의 PAGE_SIZE_OPTIONS (PostListPage, AdminPostListPage) 와 맞춘다. */
	@Min(1)
	@Max(100)
	private int size = 15;

	/** 기본 정렬 : 작성일 내림차순 (최신 글 먼저) */
	public static final String DEFAULT_SORT = "createdAt";
	public static final String DEFAULT_ORDER = "desc";

	/** 정렬 컬럼 : no(번호) | title | writer | createdAt | viewCnt (생략하거나 비우면 작성일) */
	@Pattern(regexp = "^(no|title|writer|createdAt|viewCnt)?$")
	private String sort = DEFAULT_SORT;

	/** 정렬 방향 : asc | desc (생략하거나 비우면 내림차순) */
	@Pattern(regexp = "^(asc|desc)?$")
	private String order = DEFAULT_ORDER;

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
	 * 페이지의 시작 위치를 계산한다. (SQL LIMIT 의 OFFSET)
	 * @return (page - 1) * size
	 */
	public int getOffset() {
		return (page - 1) * size;
	}

	/**
	 * 조회하는 사용자 ID (서비스가 로그인 사용자로 채운다. 요청 값은 쓰지 않는다)
	 * 비밀글 본문은 작성자·관리자만 내용 검색에 걸리게 한다. (검색 결과로 비밀글 내용을 짐작하지 못하게)
	 * setter 를 만들지 않는다. 이 VO 는 쿼리 문자열로 바인딩되는데(WebDataBinder 는 setter 로 값을 넣는다),
	 * {@code @JsonIgnore} 는 JSON 에만 적용되므로 setter 가 있으면 ?viewerAdmin=true 가 그대로 들어온다. (대량 할당)
	 */
	@JsonIgnore
	@Schema(hidden = true)
	@Setter(AccessLevel.NONE)
	private String viewerId;

	/** 조회하는 사용자가 관리자인지 (서비스가 채운다. 관리자는 비밀글 본문도 검색한다. setter 를 만들지 않는 이유는 viewerId 와 같다) */
	@JsonIgnore
	@Schema(hidden = true)
	@Setter(AccessLevel.NONE)
	private boolean viewerAdmin;

	/**
	 * 조회하는 사용자를 정한다. 서비스만 부른다. (이름이 setXxx 가 아니므로 요청 파라미터로 바인딩되지 않는다)
	 * @param viewerId 로그인 사용자 ID (없으면 null)
	 * @param viewerAdmin 관리자 여부
	 */
	public void applyViewer(String viewerId, boolean viewerAdmin) {
		this.viewerId = viewerId;
		this.viewerAdmin = viewerAdmin;
	}
}
