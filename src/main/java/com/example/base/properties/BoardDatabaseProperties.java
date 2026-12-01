package com.example.base.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Pattern;

/**
 * BoardDatabaseProperties.java
 * @Description
 * <pre>
 *     사용 DB 설정 (application.yml board.database.*)
 *       - type : mysql(기본) 또는 postgresql. 실행할 때 -Dusedb=postgresql (또는 환경변수 USEDB) 로 고른다.
 *                application.yml 이 board.database.type 을 ${usedb:mysql} 로 받으므로 둘 다 없으면 mysql 이다.
 *         이 값으로 정해지는 것
 *           1. MyBatis 매퍼 XML 위치 : classpath:sqlmap/{type}/**{@literal /}*.xml (MyBatisConfig)
 *              매퍼 인터페이스(Java)는 DB 와 관계없이 하나이고, 같은 namespace·id 의 SQL 을 DB 별 폴더에 따로 둔다.
 *           2. 접속 정보 : spring.datasource.url 등 = board.datasource.{type}.* (운영은 spring.datasource.* 에 직접)
 *       - 위 두 곳은 이 값을 폴더·설정 이름으로 그대로 쓰므로 소문자 mysql / postgresql 만 받는다.
 *         다른 값(오타, 대문자 등)이면 매퍼 XML 을 하나도 찾지 못한 채 기동되므로 여기서 검증해 기동을 멈춘다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.28
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.28        iwlee               최초 생성
 * 2026.12.01        iwlee               매퍼 XML 위치 설명을 MyBatisConfig 기준으로 갱신
 * 2026.12.01        iwlee               운영 DB 접속 정보 설명 갱신 (환경변수 → Jasypt 암호화 값)
 * </pre>
 */
@Validated
@ConfigurationProperties(prefix = "board.database")
public record BoardDatabaseProperties(
	/*
	 * 레코드 헤더는 본문의 상수(MYSQL 등)를 이름만으로 참조할 수 없으므로 문자열을 그대로 쓴다.
	 * 값을 바꾸면 아래 상수와 application.yml 의 ${usedb:mysql}, sqlmap 폴더 이름을 함께 바꾼다.
	 */
	@DefaultValue("mysql") @Pattern(regexp = "mysql|postgresql",
		message = "board.database.type(-Dusedb) 는 mysql 또는 postgresql 이어야 한다.") String type) {

	/** MySQL 9.x */
	public static final String MYSQL = "mysql";

	/** PostgreSQL 18.x */
	public static final String POSTGRESQL = "postgresql";

	/**
	 * PostgreSQL 을 쓰는지 알려 준다.
	 * @return type 이 postgresql 이면 true
	 */
	public boolean isPostgresql() {
		return POSTGRESQL.equals(type);
	}
}
