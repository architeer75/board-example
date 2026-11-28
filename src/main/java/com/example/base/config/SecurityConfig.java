package com.example.base.config;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.LocaleResolver;

import com.example.base.filter.TraceIdFilter;
import com.example.base.interceptor.HttpInterceptor;
import com.example.base.security.RememberMeFilter;
import com.example.base.security.SessionAuthenticationEntryPoint;
import com.example.base.security.UserSessionSecurityContextRepository;
import com.example.base.service.LoginTokenService;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * SecurityConfig.java
 * @Description
 * <pre>
 *     보안 설정 (로그인 세션 강제, CORS 허용 origin 제한)
 *       - /api/** 는 로그인 세션이 있어야 한다. (로그인/로그아웃, 회원 가입, 주소 검색, Swagger 제외)
 *         세션이 없거나 만료되면 401 (LOGIN_REQUIRED / SESSION_EXPIRED) JSON 을 응답하고
 *         프론트엔드가 그 메시지와 함께 로그인 화면으로 보낸다.
 *       - 화면(React 정적 리소스 index.html, assets/**)은 로그인 화면을 그리기 위해 누구나 받을 수 있다.
 *         화면 데이터는 모두 /api/** 로 오므로 로그인 없이는 아무것도 볼 수 없다.
 *       - 세션 정보의 원본은 HttpSession 의 UserSessionVo 하나다. (UserSessionSecurityContextRepository)
 *       - CSRF : 세션 쿠키를 SameSite=Lax 로 내려 다른 사이트에서 보낸 POST/PUT/DELETE 에는 쿠키가 붙지 않고,
 *         API 는 JSON/multipart 만 받으며 CORS 로 허용 origin 을 제한하므로 CSRF 토큰은 쓰지 않는다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.02
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.02        iwlee               최초 생성
 * 2026.11.08        iwlee               CORS 허용 헤더에 Accept-Language 추가 (다국어)
 * 2026.11.09        iwlee               로그인 세션 강제 (무세션 → HttpSession + UserSessionVo), CORS 쿠키 허용
 * 2026.11.09        iwlee               CORS 에 Trace ID 헤더(X-Correlation-Id) 허용/노출
 * 2026.11.09        iwlee               CORS 에 화면 ID 헤더(X-Screen-Id) 허용
 * 2026.11.10        iwlee               CORS 에 Content-Disposition 노출 (엑셀 다운로드 파일명)
 * 2026.11.12        iwlee               회원 가입 API 를 로그인 없이 호출할 수 있도록 추가
 * 2026.11.12        iwlee               도로명주소 검색 API 를 로그인 없이 호출할 수 있도록 추가 (회원 가입 화면)
 * 2026.11.25        iwlee               관리자 로그인(어드민) API 를 로그인 없이 호출할 수 있도록 추가
 * 2026.11.25        iwlee               자동 로그인 필터(RememberMeFilter) 추가
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * </pre>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

	/** 로그인 없이 호출할 수 있는 API */
	private static final String[] PUBLIC_API = {
		"/api/auth/v1/login",
		"/api/auth/v1/admin/login",
		"/api/auth/v1/logout",
		"/api/user/v1/signup",
		"/api/zipcode/v1/addresses",
		"/api/swagger", "/api/swagger-ui/**", "/api/api-docs", "/api/api-docs/**",
	};

	/**
	 * Spring Security 필터 체인을 구성한다.
	 * 세션 기반 인증(UserSessionSecurityContextRepository), 자동 로그인 필터, 공개 API 목록, 401 응답 형식을 정한다.
	 * @param http 보안 설정 빌더
	 * @param objectMapper 401 오류 본문(JSON)을 만들 때 쓴다
	 * @param messageSource 401 오류 메시지를 찾을 때 쓴다
	 * @param localeResolver 401 오류 메시지의 언어를 정할 때 쓴다
	 * @param loginTokenService 자동 로그인 필터가 쓰는 토큰 서비스
	 * @return 보안 필터 체인
	 * @throws Exception 보안 설정을 만들지 못한 경우
	 */
	@Bean
	public SecurityFilterChain filterChain(HttpSecurity http, ObjectMapper objectMapper, MessageSource messageSource,
		LocaleResolver localeResolver, LoginTokenService loginTokenService) throws Exception {
		http
			.csrf(AbstractHttpConfigurer::disable)
			.cors(Customizer.withDefaults())
			.httpBasic(AbstractHttpConfigurer::disable)
			.formLogin(AbstractHttpConfigurer::disable)
			// 로그아웃은 AuthController 에서 세션을 무효화한다. (JSON 응답, Swagger 문서화)
			.logout(AbstractHttpConfigurer::disable)
			// 401 시 요청을 세션에 저장하지 않는다. (익명 요청으로 세션이 생기지 않도록)
			.requestCache(AbstractHttpConfigurer::disable)
			.securityContext(context -> context
				.securityContextRepository(new UserSessionSecurityContextRepository()))
			/*
			 * 세션이 없고 자동 로그인 쿠키가 있으면 로그인 세션을 만든 뒤 보안 컨텍스트를 읽게 한다.
			 * (Bean 으로 등록하면 서블릿 필터로도 한 번 더 등록되므로 여기서만 만든다)
			 */
			.addFilterBefore(new RememberMeFilter(loginTokenService), SecurityContextHolderFilter.class)
			// 세션은 로그인할 때만 만든다. 세션 고정 공격 방지는 로그인 시 세션을 새로 발급하는 것으로 처리한다.
			.sessionManagement(session -> session
				.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
				.sessionFixation(fixation -> fixation.none()))
			.exceptionHandling(ex -> ex
				.authenticationEntryPoint(
					new SessionAuthenticationEntryPoint(objectMapper, messageSource, localeResolver)))
			.authorizeHttpRequests(auth -> auth
				.requestMatchers(PUBLIC_API).permitAll()
				.requestMatchers("/api/**").authenticated()
				// React 정적 리소스, /error, /actuator/health
				.anyRequest().permitAll());
		return http.build();
	}

	/**
	 * 비밀번호 해시 비교기를 만든다.
	 * {@code {bcrypt}} 같은 접두어로 알고리즘을 구분한다. (TB_BOARD_USER.PASSWORD 참고)
	 * @return 위임형 비밀번호 인코더
	 */
	@Bean
	public PasswordEncoder passwordEncoder() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

	/**
	 * CORS 설정을 만든다.
	 * local 에서는 개발 서버(9090)가 백엔드(8080)를 직접 호출하므로 세션 쿠키를 주고받도록 allowCredentials 를 켠다.
	 * @param allowedOrigins 허용할 화면 주소 목록 ({@code board.cors.allowed-origins}, 비어 있으면 같은 출처만)
	 * @return 경로별 CORS 설정
	 */
	@Bean
	public CorsConfigurationSource corsConfigurationSource(
		@Value("${board.cors.allowed-origins:}") List<String> allowedOrigins) {
		CorsConfiguration config = new CorsConfiguration();
		config.setAllowedOrigins(allowedOrigins);
		config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
		config.setAllowedHeaders(List.of("Content-Type", "Accept", "Accept-Language",
			TraceIdFilter.TRACE_ID_HEADER, HttpInterceptor.SCREEN_ID_HEADER));
		// 다른 origin(개발 서버 9090)의 화면 스크립트에서도 응답의 Trace ID 와 다운로드 파일명을 읽을 수 있게 한다.
		config.setExposedHeaders(List.of(TraceIdFilter.TRACE_ID_HEADER, HttpHeaders.CONTENT_DISPOSITION));
		config.setAllowCredentials(true);
		config.setMaxAge(3600L);

		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/api/**", config);
		return source;
	}
}
