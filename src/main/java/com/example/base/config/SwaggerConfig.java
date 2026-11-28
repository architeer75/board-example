package com.example.base.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;

/**
 * SwaggerConfig.java
 * @Description
 * <pre>
 *     OpenAPI(Swagger) 문서 설정
 * </pre>
 * @Author iwlee
 * @Since 2026.11.02
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.02        iwlee               최초 생성
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * </pre>
 */
@Configuration
public class SwaggerConfig {

	/**
	 * Swagger(OpenAPI) 문서의 제목·설명·버전을 정한다.
	 * @return OpenAPI 문서 정보
	 */
	@Bean
	public OpenAPI openApi() {
		return new OpenAPI().info(new Info()
			.title("Board App API")
			.description("게시판 샘플 애플리케이션의 백엔드 REST API")
			.version("v1"));
	}
}
