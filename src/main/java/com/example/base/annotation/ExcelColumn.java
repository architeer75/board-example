package com.example.base.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * ExcelColumn.java
 * @Description
 * <pre>
 *     엑셀 다운로드/업로드 대상 컬럼 지정 (ExcelUtils 가 이 애너테이션이 붙은 멤버만 열로 만든다)
 *
 *       - 필드 또는 인자 없는 getter 에 붙인다. 상위 클래스(BaseVo 등)의 필드는 하위 VO 에서
 *         getter 를 재정의해 붙이면 그 VO 의 엑셀에만 들어간다.
 *       - 열 순서는 order 오름차순, 같으면 선언 순(상위 클래스 → 하위 클래스, 필드 → getter)이다.
 *       - 값 변환 : 숫자/날짜는 엑셀 숫자·날짜 셀, Boolean 은 Y/N, 그 밖에는 문자열(toString)
 *       - 업로드(ExcelUtils.read) : 첫 행의 헤더 이름으로 열을 찾아 필드(또는 getter 에 짝이 되는 setter)에 넣는다.
 *         지원 타입은 String, Boolean(Y/N), Integer/Long/BigDecimal, LocalDate/LocalDateTime 이다.
 *
 *     예)
 *       &#64;ExcelColumn(header = "제목", order = 3, width = 60)
 *       private String title;
 * </pre>
 * @Author iwlee
 * @Since 2026.11.10
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.10        iwlee               최초 생성
 * 2026.11.11        iwlee               헤더 메모(comment) 추가 (업로드 양식의 입력 안내)
 * 2026.11.28        iwlee               애너테이션 요소 Javadoc 에 return 태그 추가 (Checkstyle)
 * </pre>
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.FIELD, ElementType.METHOD})
public @interface ExcelColumn {

	/**
	 * 헤더(첫 행)에 표시할 열 이름을 지정한다.
	 * @return 열 이름 (업로드 시 이 이름으로 열을 찾는다)
	 */
	String header();

	/**
	 * 열 순서(오름차순)를 지정한다. 생략하면 선언 순서대로 맨 뒤에 붙는다.
	 * @return 열 순서
	 */
	int order() default Integer.MAX_VALUE;

	/**
	 * 열 너비(문자 수 기준)를 지정한다. 0 이하이면 헤더 길이로 정한다.
	 * @return 열 너비
	 */
	double width() default 0;

	/**
	 * 엑셀 표시 형식(예: "#,##0", "yyyy-mm-dd")을 지정한다. 생략하면 날짜만 기본 형식을 쓰고 나머지는 일반 형식이다.
	 * 날짜 기본 형식 : LocalDate "yyyy-mm-dd", 그 밖의 날짜·시각 "yyyy-mm-dd hh:mm:ss"
	 * @return 엑셀 표시 형식 (빈 문자열이면 기본 형식)
	 */
	String format() default "";

	/**
	 * 헤더 셀 메모(엑셀에서 헤더에 마우스를 올리면 보인다)를 지정한다. 업로드 양식의 입력 안내에 쓴다.
	 * @return 헤더 셀 메모 (빈 문자열이면 메모 없음)
	 */
	String comment() default "";
}
