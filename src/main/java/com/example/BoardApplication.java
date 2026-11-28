package com.example;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

import com.example.base.listener.ApplicationLifecycleLogger;

/**
 * BoardApplication.java
 * @Description
 * <pre>
 *     게시판 샘플 애플리케이션 진입점
 * </pre>
 * @Author iwlee
 * @Since 2026.11.02
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.02        iwlee               최초 생성
 * 2026.11.07        iwlee               @ConfigurationProperties 스캔 추가 (첨부 파일 설정)
 * 2026.11.08        iwlee               기동/종료/기동 실패 로그 리스너 등록
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * </pre>
 */
@ConfigurationPropertiesScan
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class BoardApplication {

	/**
	 * 애플리케이션을 시작한다.
	 * 컨텍스트를 만들기 전에 기동·종료 로그 리스너를 등록해, 빈 생성 중 실패(DB 접속 실패 등)도 로그에 남긴다.
	 * @param args 실행 인자 (예: {@code --spring.profiles.active=dev})
	 */
	public static void main(String[] args) {
		SpringApplication application = new SpringApplication(BoardApplication.class);
		// 빈 생성 전에 실패해도 받을 수 있도록 컨텍스트 생성 전에 등록한다.
		application.addListeners(new ApplicationLifecycleLogger());
		application.run(args);
	}
}
