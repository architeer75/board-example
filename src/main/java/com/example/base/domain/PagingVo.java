package com.example.base.domain;

import java.util.List;

import lombok.Getter;

/**
 * PagingVo.java
 * @Description
 * <pre>
 *     목록 페이징 응답
 * </pre>
 * @Author iwlee
 * @Since 2026.11.02
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.02        iwlee               최초 생성
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * </pre>
 */
@Getter
public class PagingVo<T> {

	private final List<T> content;
	private final int page;
	private final int size;
	private final long totalCount;
	private final int totalPages;

	/**
	 * 한 페이지 목록과 페이지 정보를 만든다. 전체 페이지 수는 전체 건수와 페이지 크기로 계산한다.
	 * @param content 현재 페이지의 목록
	 * @param page 현재 페이지 (1부터)
	 * @param size 페이지 크기
	 * @param totalCount 전체 건수
	 */
	public PagingVo(List<T> content, int page, int size, long totalCount) {
		this.content = content;
		this.page = page;
		this.size = size;
		this.totalCount = totalCount;
		this.totalPages = (int)Math.ceil((double)totalCount / size);
	}
}
