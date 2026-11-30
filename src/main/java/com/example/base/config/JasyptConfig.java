package com.example.base.config;

import org.apache.commons.lang3.StringUtils;
import org.jasypt.encryption.StringEncryptor;
import org.jasypt.encryption.pbe.PooledPBEStringEncryptor;
import org.jasypt.encryption.pbe.config.SimpleStringPBEConfig;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.EnumerablePropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.StandardEnvironment;

/**
 * JasyptConfig.java
 * @Description
 * <pre>
 *     프로퍼티 암복호화 Config
 *       - 암호화키는 OS 환경변수 JASYPT_ENCRYPTOR_PASSWORD 로만 전달한다.
 *         JVM 시스템 프로퍼티(-Djasypt.encryptor.password=...)나 명령줄 인자(--jasypt.encryptor.password=...)는
 *         ps -ef, 작업 관리자, 기동 스크립트에 평문으로 남으므로 받지 않는다.
 *         Spring Environment 는 이 키를 명령줄 인자 → 시스템 프로퍼티 → 환경변수 → application.yml 순서로 찾으므로
 *         Environment.getProperty 를 쓰지 않고 환경변수 프로퍼티 소스에서만 읽는다.
 *         다른 곳(-D, --, application.yml)에 키가 있으면 기동을 멈춰 잘못된 전달 방법을 바로 알게 한다.
 *       - application.yml 에서는 ENC(암호문) 형태로 사용한다.
 *       - 암호문 생성/검증 : main 메서드 참고
 * </pre>
 * @Author iwlee
 * @Since 2026.11.28
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.28        iwlee               최초 생성
 * 2026.11.30        iwlee               암호화키를 환경변수 JASYPT_ENCRYPTOR_PASSWORD 로만 받도록 변경 (-D, -- 인자, 설정 파일이면 기동 중단)
 * </pre>
 */
@Configuration
public class JasyptConfig {

	/** 환경변수 이외의 곳(-D, --, application.yml)에 있으면 기동을 멈추는 프로퍼티 키 (환경변수 이름의 점 표기) */
	static final String PASSWORD_PROPERTY = "jasypt.encryptor.password";

	/** 암호화키를 받는 유일한 경로인 OS 환경변수 이름 */
	static final String PASSWORD_ENV = "JASYPT_ENCRYPTOR_PASSWORD";

	/**
	 * 설정값의 {@code ENC(...)} 를 복호화할 Jasypt 암복호화기를 만든다.
	 * jasypt-spring-boot 는 이름이 jasyptStringEncryptor 인 빈을 찾아 쓴다.
	 * @param environment 스프링 환경 (환경변수 프로퍼티 소스에서 JASYPT_ENCRYPTOR_PASSWORD 만 읽는다)
	 * @return 암복호화기
	 */
	@Bean("jasyptStringEncryptor")
	public StringEncryptor encryptor(ConfigurableEnvironment environment) {
		rejectNonEnvPassword(environment);
		return createEncryptor(readPasswordFromEnv(environment));
	}

	/**
	 * 환경변수가 아닌 프로퍼티 소스에 암호화키가 있으면 기동을 멈춘다.
	 * 이름으로 찾을 수 있는(Enumerable) 소스만 본다. Spring Boot 가 모든 소스를 묶어 붙이는 configurationProperties 소스는
	 * Enumerable 이 아니므로 자연히 빠지고, 환경변수 소스는 이름으로 뺀다. (값이 무엇인지는 메시지에 넣지 않는다)
	 * @param environment 스프링 환경
	 */
	static void rejectNonEnvPassword(ConfigurableEnvironment environment) {
		for (PropertySource<?> source : environment.getPropertySources()) {
			if (StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME.equals(source.getName())
				|| !(source instanceof EnumerablePropertySource<?>)) {
				continue;
			}
			if (source.containsProperty(PASSWORD_PROPERTY)) {
				throw new IllegalStateException("Jasypt 암호화키를 " + source.getName() + " 에서 받을 수 없습니다. "
					+ "-D, -- 인자, 설정 파일의 " + PASSWORD_PROPERTY + " 를 지우고 환경변수 " + PASSWORD_ENV + " 로만 전달하세요.");
			}
		}
	}

	/**
	 * 환경변수 프로퍼티 소스에서만 키를 읽는다. (테스트는 이 소스를 바꿔 끼워 OS 환경변수 없이 검증한다)
	 * @param environment 스프링 환경
	 * @return 환경변수 JASYPT_ENCRYPTOR_PASSWORD 의 값, 없으면 null
	 */
	static String readPasswordFromEnv(ConfigurableEnvironment environment) {
		PropertySource<?> env = environment.getPropertySources()
			.get(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
		Object value = env == null ? null : env.getProperty(PASSWORD_ENV);
		return value == null ? null : value.toString();
	}

	/** 운영 빈과 main 도구가 같은 알고리즘 설정을 쓰도록 한 곳에서 만든다. */
	static StringEncryptor createEncryptor(String password) {
		if (StringUtils.isBlank(password)) {
			throw new IllegalStateException(
				"Jasypt 암호화키가 없습니다. 환경변수 " + PASSWORD_ENV + " 를 설정하세요.");
		}
		SimpleStringPBEConfig config = new SimpleStringPBEConfig();
		config.setPassword(password);
		config.setAlgorithm("PBEWITHHMACSHA512ANDAES_256");
		config.setKeyObtentionIterations("1000");
		config.setPoolSize("1");
		config.setSaltGeneratorClassName("org.jasypt.salt.RandomSaltGenerator");
		config.setIvGeneratorClassName("org.jasypt.iv.RandomIvGenerator");
		config.setStringOutputType("base64");

		PooledPBEStringEncryptor encryptor = new PooledPBEStringEncryptor();
		encryptor.setConfig(config);
		return encryptor;
	}

	/**
	 * 암복호화 도구. 키는 환경변수 JASYPT_ENCRYPTOR_PASSWORD 에서 읽는다.
	 * <pre>
	 *   암호화 : java ... com.example.base.config.JasyptConfig 평문1 평문2 ...
	 *   복호화 : java ... com.example.base.config.JasyptConfig -d 암호문1 암호문2 ...
	 * </pre>
	 * 같은 평문이라도 실행할 때마다 암호문이 달라진다. (Random Salt/IV)
	 * @param args 평문 목록, 또는 {@code -d} 와 암호문 목록
	 */
	public static void main(String[] args) {
		StringEncryptor encryptor = createEncryptor(System.getenv(PASSWORD_ENV));
		boolean decrypt = args.length > 0 && "-d".equals(args[0]);
		for (int i = decrypt ? 1 : 0; i < args.length; i++) {
			String value = args[i];
			if (decrypt) {
				String cipher = value.startsWith("ENC(") && value.endsWith(")")
					? value.substring(4, value.length() - 1) : value;
				System.out.println(encryptor.decrypt(cipher));
			} else {
				System.out.println("ENC(" + encryptor.encrypt(value) + ")");
			}
		}
	}
}
