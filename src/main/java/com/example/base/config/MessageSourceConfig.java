package com.example.base.config;

import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.MessageSourceAccessor;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;

/**
 * MessageSourceConfig.java
 * @Description
 * <pre>
 *     번들 메시지 Config
 *       - 메시지 파일 : classpath:/message/messages.properties (기본 = 한국어)
 *                       messages_en / _de / _fr / _zh / _ja.properties (영어, 독일어, 프랑스어, 중국어, 일본어)
 *       - 사용 언어   : 요청의 Accept-Language 헤더 (Spring Boot 기본 LocaleResolver, application.yml 의 spring.web.locale*)
 *                       헤더가 없으면 spring.web.locale(ko), 지원하지 않는 언어면 기본 파일(한국어)을 쓴다.
 *       - Bean Validation 메시지({jakarta.validation.constraints.NotBlank.message} 등)도 이 메시지소스에서 먼저 찾는다.
 * </pre>
 * @Author iwlee
 * @Since 2026.07.05
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.07.05        iwlee               최초 생성
 * 2026.11.08        iwlee               다국어(ko/en/de/fr/zh/ja) 지원, MessageSourceAccessor 빈 이름 정리
 * </pre>
 */
@Configuration
public class MessageSourceConfig {

	@Bean
	MessageSource messageSource() {
		ReloadableResourceBundleMessageSource messageSource = new ReloadableResourceBundleMessageSource();
		messageSource.setBasename("classpath:/message/messages");
		messageSource.setDefaultEncoding("UTF-8");
		messageSource.setCacheSeconds(60);
		// 지원하지 않는 언어로 요청하면 서버 OS 언어가 아니라 기본 파일(messages.properties = 한국어)을 쓴다.
		messageSource.setFallbackToSystemLocale(false);
		messageSource.setUseCodeAsDefaultMessage(true);

		return messageSource;
	}

	/** Locale 을 생략하면 현재 요청의 Locale(LocaleContextHolder)로 조회한다. */
	@Bean
	MessageSourceAccessor messageSourceAccessor(MessageSource messageSource) {
		return new MessageSourceAccessor(messageSource);
	}
}
