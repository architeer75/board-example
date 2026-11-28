package com.example.base.config;

import org.springframework.boot.validation.MessageInterpolatorFactory;
import org.springframework.context.MessageSource;
import org.springframework.context.support.MessageSourceAccessor;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

/**
 * TestMessageSources.java
 * @Description
 * <pre>
 *     테스트용 메시지소스 / Validator (실제 messages*.properties 를 쓰는 MessageSourceConfig 설정 그대로)
 *       - 다른 패키지 테스트에서 package-private 인 MessageSourceConfig.messageSource() 를 쓰기 위한 도우미
 *       - validator() 는 Spring Boot(ValidationAutoConfiguration)와 같이 MessageInterpolatorFactory 로
 *         Bean Validation 메시지({valid.size.max} 등)를 메시지소스에서 찾고, {max} 같은 속성값은 그대로 치환한다.
 *         다 쓰면 close() 한다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.11
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.11        iwlee               최초 생성
 * 2026.11.28        iwlee               공개 메서드 Javadoc 추가 (Checkstyle)
 * </pre>
 */
public final class TestMessageSources {

	private TestMessageSources() {
	}

	/**
	 * 실제 messages*.properties 를 읽는 메시지소스를 만든다.
	 * @return MessageSourceConfig 와 같은 설정의 메시지소스
	 */
	public static MessageSource messageSource() {
		return new MessageSourceConfig().messageSource();
	}

	/**
	 * 기본 Locale 로 메시지를 꺼내는 접근자를 만든다.
	 * @return 메시지소스 접근자
	 */
	public static MessageSourceAccessor accessor() {
		return new MessageSourceAccessor(messageSource());
	}

	/**
	 * 메시지소스로 검증 메시지를 만드는 Validator 를 만든다. 다 쓰면 close() 한다.
	 * @return 초기화한 Validator
	 */
	public static LocalValidatorFactoryBean validator() {
		LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
		validator.setMessageInterpolator(new MessageInterpolatorFactory(messageSource()).getObject());
		validator.afterPropertiesSet();
		return validator;
	}
}
