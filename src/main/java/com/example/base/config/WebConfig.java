package com.example.base.config;

import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.web.WebProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.DispatcherServlet;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;
import org.springframework.web.servlet.i18n.FixedLocaleResolver;

import com.example.base.interceptor.AdminInterceptor;
import com.example.base.interceptor.HttpInterceptor;

import lombok.RequiredArgsConstructor;

/**
 * WebConfig.java
 * @Description
 * <pre>
 *     Spring MVC 설정
 * </pre>
 * @Author iwlee
 * @Since 2026.11.02
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.02        iwlee               최초 생성
 * 2026.11.08        iwlee               다국어 LocaleResolver(Accept-Language + 지원 언어 목록) 추가
 * 2026.11.09        iwlee               요청/응답 로그에서 Swagger 경로 제외
 * 2026.11.25        iwlee               어드민 API 권한 검사(AdminInterceptor), /admin 주소를 어드민 화면으로 연결
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * </pre>
 */
@Configuration
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {

	private final HttpInterceptor httpInterceptor;
	private final AdminInterceptor adminInterceptor;

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		// Swagger UI 는 화면 리소스(js/css)도 /api/swagger-ui/** 로 받으므로 요청/응답 로그에서 뺀다.
		registry.addInterceptor(httpInterceptor)
			.addPathPatterns("/api/**")
			.excludePathPatterns("/api/swagger", "/api/swagger-ui/**", "/api/api-docs", "/api/api-docs/**");
		// 어드민 API 는 관리자만 호출한다. 요청/응답 로그(httpInterceptor)가 먼저 실행되어 403 응답도 로그에 남는다.
		registry.addInterceptor(adminInterceptor)
			.addPathPatterns("/api/admin/**");
	}

	/**
	 * 어드민 주소 : 화면은 HashRouter 이므로 실제 화면 주소는 /#/admin 이다.
	 * 운영(jar)에서 /admin 으로 들어와도 어드민 화면이 열리도록 /#/admin 으로 보낸다. (개발 서버는 vite.config.ts)
	 * @param registry 뷰 컨트롤러 등록기
	 */
	@Override
	public void addViewControllers(ViewControllerRegistry registry) {
		registry.addRedirectViewController("/admin", "/#/admin");
		registry.addRedirectViewController("/admin/", "/#/admin");
	}

	/**
	 * 응답 메시지 언어 결정 (Spring Boot 기본 LocaleResolver 를 대체한다. 빈 이름은 반드시 localeResolver)
	 *   - spring.web.locale-resolver=accept-header(기본) : Accept-Language 의 언어를 우선순위(q) 순으로 보고
	 *     지원 언어(board.web.supported-locales) 중 처음 일치하는 언어를 쓴다. (예: "es,en;q=0.5" → en)
	 *     일치하는 언어가 없거나 헤더가 없으면 spring.web.locale(ko)을 쓴다.
	 *   - spring.web.locale-resolver=fixed : 항상 spring.web.locale 을 쓴다.
	 */
	@Bean(DispatcherServlet.LOCALE_RESOLVER_BEAN_NAME)
	LocaleResolver localeResolver(WebProperties webProperties,
		@Value("${board.web.supported-locales}") List<Locale> supportedLocales) {
		Locale defaultLocale = webProperties.getLocale() == null ? Locale.KOREAN : webProperties.getLocale();
		if (webProperties.getLocaleResolver() == WebProperties.LocaleResolver.FIXED) {
			return new FixedLocaleResolver(defaultLocale);
		}
		AcceptHeaderLocaleResolver resolver = new AcceptHeaderLocaleResolver();
		resolver.setSupportedLocales(supportedLocales);
		resolver.setDefaultLocale(defaultLocale);
		return resolver;
	}
}
