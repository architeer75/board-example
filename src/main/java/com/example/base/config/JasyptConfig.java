package com.example.base.config;

import org.apache.commons.lang3.StringUtils;
import org.jasypt.encryption.StringEncryptor;
import org.jasypt.encryption.pbe.PooledPBEStringEncryptor;
import org.jasypt.encryption.pbe.config.SimpleStringPBEConfig;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * JasyptConfig.java
 * @Description
 * <pre>
 *     프로퍼티 암복호화 Config
 *       - 암호화키는 OS 환경변수 JASYPT_ENCRYPTOR_PASSWORD 로 전달한다.
 *         (Spring relaxed binding 으로 jasypt.encryptor.password 와 같은 값이며,
 *          -Djasypt.encryptor.password=... 로 전달해도 된다.)
 *       - application.yml 에서는 ENC(암호문) 형태로 사용한다.
 *       - 암호문 생성/검증 : main 메서드 참고
 * </pre>
 * @Author iwlee
 * @Since 2026.07.05
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.07.05        iwlee               최초 생성
 * 2026.11.08        iwlee               하드코딩된 암호화키 제거, 키 누락 시 기동 실패 처리, 암복호화 main 정리
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * </pre>
 */
@Configuration
public class JasyptConfig {

	/** 환경변수 JASYPT_ENCRYPTOR_PASSWORD 에 대응하는 프로퍼티 키 */
	private static final String PASSWORD_PROPERTY = "jasypt.encryptor.password";
	private static final String PASSWORD_ENV = "JASYPT_ENCRYPTOR_PASSWORD";

	/**
	 * 설정값의 {@code ENC(...)} 를 복호화할 Jasypt 암복호화기를 만든다.
	 * jasypt-spring-boot 는 이름이 jasyptStringEncryptor 인 빈을 찾아 쓴다.
	 * @param environment 스프링 환경 (키 JASYPT_ENCRYPTOR_PASSWORD 를 읽는다)
	 * @return 암복호화기
	 */
	@Bean("jasyptStringEncryptor")
	public StringEncryptor encryptor(Environment environment) {
		return createEncryptor(environment.getProperty(PASSWORD_PROPERTY));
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
