package com.example.base.config;

import static com.example.base.config.JasyptConfig.PASSWORD_ENV;
import static com.example.base.config.JasyptConfig.PASSWORD_PROPERTY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;

import org.jasypt.encryption.StringEncryptor;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;

/**
 * JasyptConfigTest.java
 * @Description
 * <pre>
 *     Jasypt 암호화키 전달 경로 검증
 *       - 키는 환경변수 JASYPT_ENCRYPTOR_PASSWORD 로만 받는다.
 *       - -D 시스템 프로퍼티, -- 명령줄 인자, 설정 파일에 키가 있으면 기동을 멈춘다. (ps -ef 로 키가 보이지 않게)
 *     OS 환경변수·JVM 시스템 프로퍼티를 바꾸지 않도록 프로퍼티 소스를 직접 바꿔 끼운 환경으로 검증한다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.30
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.30        iwlee               최초 생성
 * </pre>
 */
class JasyptConfigTest {

	private static final String KEY = "test-key";

	private final JasyptConfig config = new JasyptConfig();

	@Test
	void 환경변수의_키로_암복호화한다() {
		StandardEnvironment environment = environment(KEY);

		StringEncryptor encryptor = config.encryptor(environment);

		assertEquals("plain", encryptor.decrypt(encryptor.encrypt("plain")));
	}

	@Test
	void 환경변수에_키가_없으면_기동하지_않는다() {
		StandardEnvironment environment = environment(null);

		IllegalStateException exception = assertThrows(IllegalStateException.class,
			() -> config.encryptor(environment));
		assertTrue(exception.getMessage().contains(PASSWORD_ENV));
	}

	@Test
	void 시스템_프로퍼티로_키를_주면_기동하지_않는다() {
		StandardEnvironment environment = environment(KEY);
		environment.getPropertySources().replace(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME,
			new MapPropertySource(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME,
				Map.of(PASSWORD_PROPERTY, "secret")));

		IllegalStateException exception = assertThrows(IllegalStateException.class,
			() -> config.encryptor(environment));
		assertTrue(exception.getMessage().contains(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME));
		// 거절 메시지에 키 값을 남기지 않는다. (로그에 평문 키가 찍히지 않게)
		assertFalse(exception.getMessage().contains("secret"));
	}

	@Test
	void 명령줄_인자로_키를_주면_기동하지_않는다() {
		StandardEnvironment environment = environment(KEY);
		environment.getPropertySources().addFirst(
			new MapPropertySource("commandLineArgs", Map.of(PASSWORD_PROPERTY, "secret")));

		assertThrows(IllegalStateException.class, () -> config.encryptor(environment));
	}

	/**
	 * 환경변수 소스만 지정한 값으로 바꾸고, 시스템 프로퍼티 소스는 비운 스프링 환경을 만든다.
	 * @param envKey 환경변수 JASYPT_ENCRYPTOR_PASSWORD 의 값 (null 이면 환경변수 없음)
	 * @return 스프링 환경
	 */
	private static StandardEnvironment environment(String envKey) {
		StandardEnvironment environment = new StandardEnvironment();
		MutablePropertySources sources = environment.getPropertySources();
		Map<String, Object> env = new HashMap<>();
		if (envKey != null) {
			env.put(PASSWORD_ENV, envKey);
		}
		sources.replace(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME,
			new SystemEnvironmentPropertySource(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME, env));
		sources.replace(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME,
			new MapPropertySource(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME, new HashMap<>()));
		return environment;
	}
}
