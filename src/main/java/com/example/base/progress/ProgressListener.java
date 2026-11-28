package com.example.base.progress;

/**
 * ProgressListener.java
 * @Description
 * <pre>
 *     오래 걸리는 처리(엑셀 업로드 일괄 등록 등)의 진행 상황을 받는 콜백
 *       - 화면에 "총 {total}개 중 {processed}개 처리 중" 을 보여 줄 때 쓴다. (NdjsonProgressStream)
 *       - 처리를 시작할 때 (0, total) 을 한 번 알리고, 이후 처리할 때마다 processed 가 늘어난다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.11
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.11        iwlee               최초 생성
 * 2026.11.28        iwlee               onProgress Javadoc 요약 문장 추가 (Checkstyle)
 * </pre>
 */
@FunctionalInterface
public interface ProgressListener {

	/** 진행 상황을 알리지 않는 리스너 (테스트, 화면 없는 호출 등) */
	ProgressListener NONE = (processed, total) -> {
		// 알리지 않는다.
	};

	/**
	 * 처리 건수가 바뀔 때마다 진행 상황을 알린다.
	 * @param processed 지금까지 처리한 건수
	 * @param total     전체 건수
	 */
	void onProgress(int processed, int total);
}
