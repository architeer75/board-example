package com.example.base.config;

import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.boot.logging.LogLevel;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

import lombok.extern.slf4j.Slf4j;

/**
 * SqlLogConfig.java
 * @Description
 * <pre>
 *     SQL 로그(P6Spy) 켜기/끄기 (application.yml board.sql-log.enabled, local/dev 는 true, 값이 없으면 true)
 *       - false 이면 P6Spy 로거(p6spy)를 OFF 로 바꾼다. P6Spy 는 로거 레벨을 먼저 보고 SQL 을 포맷하므로 끄면 포맷 비용도 들지 않는다.
 *       - 다른 빈보다 먼저 실행되는 BeanFactoryPostProcessor 에서 적용하므로 기동 중 실행되는 SQL 도 찍히지 않는다.
 *         (그래서 @ConfigurationProperties 대신 Environment 에서 직접 읽는다)
 *       - true 이면 아무것도 바꾸지 않는다. (logback-spring.xml 의 p6spy 레벨 info 그대로)
 *       - prod 프로파일에서는 이 설정 클래스를 등록하지 않는다. (@Profile("!prod"))
 *         prod 는 P6Spy 드라이버를 쓰지 않으므로 SQL 로그가 없고, board.sql-log.enabled 도 false 로 둔다.
 * </pre>
 * @Author iwlee
 * @Since 2026.12.01
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.12.01        iwlee               최초 생성
 * </pre>
 */
@Slf4j
@Configuration(proxyBeanMethods = false)
@Profile("!prod")
public class SqlLogConfig {

	/** SQL 로그 켜기/끄기 프로퍼티 */
	static final String ENABLED_PROPERTY = "board.sql-log.enabled";

	/** P6Spy Slf4JLogger 가 쓰는 로거 이름 (spy.properties appender) */
	static final String P6SPY_LOGGER = "p6spy";

	/**
	 * board.sql-log.enabled 가 false 이면 빈을 만들기 전에 P6Spy 로거를 끈다.
	 * @param environment 스프링 환경 (application.yml, 환경변수 BOARD_SQL_LOG_ENABLED 등)
	 * @return 로거 레벨을 적용하는 BeanFactoryPostProcessor
	 */
	@Bean
	static BeanFactoryPostProcessor sqlLogLevelApplier(Environment environment) {
		return beanFactory -> apply(environment, beanFactory.getBeanProvider(LoggingSystem.class)
			.getIfAvailable(() -> LoggingSystem.get(SqlLogConfig.class.getClassLoader())));
	}

	/**
	 * 설정 값에 따라 P6Spy 로거 레벨을 바꾼다.
	 * @param environment 스프링 환경
	 * @param loggingSystem 로거 레벨을 바꿀 로깅 시스템
	 * @return SQL 로그를 켜 두면 true
	 */
	static boolean apply(Environment environment, LoggingSystem loggingSystem) {
		boolean enabled = environment.getProperty(ENABLED_PROPERTY, Boolean.class, Boolean.TRUE);
		if (!enabled) {
			loggingSystem.setLogLevel(P6SPY_LOGGER, LogLevel.OFF);
			log.info("SQL 로그(P6Spy) 끔 ({}=false)", ENABLED_PROPERTY);
		}
		return enabled;
	}
}
