package com.example.base.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.boot.logging.LogLevel;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mock.env.MockEnvironment;

/**
 * SqlLogConfigTest.java
 * @Description
 * <pre>
 *     SQL 로그(P6Spy) 켜기/끄기 설정 단위 테스트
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
class SqlLogConfigTest {

	private final LoggingSystem loggingSystem = mock(LoggingSystem.class);

	/** 다른 테스트에 영향이 없도록 실제 로거 레벨을 되돌린다 (logback-spring.xml 의 info) */
	@AfterEach
	void restoreLogLevel() {
		LoggingSystem.get(getClass().getClassLoader()).setLogLevel(SqlLogConfig.P6SPY_LOGGER, LogLevel.INFO);
	}

	@Test
	void 설정이_없으면_켜_두고_로거를_바꾸지_않는다() {
		assertTrue(SqlLogConfig.apply(new MockEnvironment(), loggingSystem));

		verify(loggingSystem, never()).setLogLevel(anyString(), any());
	}

	@Test
	void true_이면_로거를_바꾸지_않는다() {
		MockEnvironment environment = new MockEnvironment().withProperty(SqlLogConfig.ENABLED_PROPERTY, "true");

		assertTrue(SqlLogConfig.apply(environment, loggingSystem));

		verify(loggingSystem, never()).setLogLevel(anyString(), any());
	}

	@Test
	void false_이면_P6Spy_로거를_끈다() {
		MockEnvironment environment = new MockEnvironment().withProperty(SqlLogConfig.ENABLED_PROPERTY, "false");

		assertFalse(SqlLogConfig.apply(environment, loggingSystem));

		verify(loggingSystem).setLogLevel(SqlLogConfig.P6SPY_LOGGER, LogLevel.OFF);
	}

	@Test
	void 스프링_컨텍스트에서_false_이면_실제_p6spy_로거가_꺼진다() {
		new ApplicationContextRunner()
			.withUserConfiguration(SqlLogConfig.class)
			.withPropertyValues(SqlLogConfig.ENABLED_PROPERTY + "=false")
			.run(context -> assertFalse(LoggerFactory.getLogger(SqlLogConfig.P6SPY_LOGGER).isErrorEnabled()));
	}

	@Test
	void prod_프로파일이면_설정_클래스를_등록하지_않는다() {
		new ApplicationContextRunner()
			.withUserConfiguration(SqlLogConfig.class)
			.withPropertyValues("spring.profiles.active=prod", SqlLogConfig.ENABLED_PROPERTY + "=false")
			.run(context -> {
				assertTrue(context.getBeansOfType(SqlLogConfig.class).isEmpty());
				assertTrue(LoggerFactory.getLogger(SqlLogConfig.P6SPY_LOGGER).isInfoEnabled());
			});
	}
}
