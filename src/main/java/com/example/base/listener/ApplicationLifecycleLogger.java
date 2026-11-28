package com.example.base.listener;

import java.util.Arrays;

import org.springframework.boot.context.event.ApplicationFailedEvent;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.core.env.Environment;

import lombok.extern.slf4j.Slf4j;

/**
 * ApplicationLifecycleLogger.java
 * @Description
 * <pre>
 *     애플리케이션 기동 완료 / 종료 / 기동 실패 로그
 *       - 빈(@Component)이 아니라 BoardApplication.main 에서 SpringApplication.addListeners 로 등록한다.
 *         {@code @EventListener} 는 빈 생성이 끝난 뒤에야 등록되어 DB 접속 실패 같은 기동 실패를 받지 못하기 때문이다.
 *       - 기동 실패의 상세 원인은 Spring Boot 가 "APPLICATION FAILED TO START" 로 함께 남긴다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.08
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.08        iwlee               최초 생성
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * 2026.11.27        iwlee               기동 완료 로그에 사용 DB(board.database.type) 추가
 * </pre>
 */
@Slf4j
public class ApplicationLifecycleLogger implements ApplicationListener<ApplicationEvent> {

	private static final String UNKNOWN_APP = "application";

	@Override
	public void onApplicationEvent(ApplicationEvent event) {
		if (event instanceof ApplicationReadyEvent ready) {
			onReady(ready);
		} else if (event instanceof ContextClosedEvent closed) {
			onClosed(closed);
		} else if (event instanceof ApplicationFailedEvent failed) {
			onFailed(failed);
		}
	}

	/** 러너까지 모두 끝나 요청을 받을 수 있는 시점 */
	private void onReady(ApplicationReadyEvent event) {
		Environment env = event.getApplicationContext().getEnvironment();
		// database 는 -Dusedb 로 고른 DB(board.database.type). 잘못된 DB 로 기동했는지 로그만 보고 알 수 있게 남긴다.
		log.info("[{}] ready to process requests. profiles={}, database={}, port={}, startup={}ms",
			appName(env), profiles(env), env.getProperty("board.database.type", "-"),
			env.getProperty("local.server.port", "-"),
			event.getTimeTaken() == null ? "-" : event.getTimeTaken().toMillis());
	}

	/** 종료 시작 시점. 이후 graceful shutdown(최대 spring.lifecycle.timeout-per-shutdown-phase)이 진행된다. */
	private void onClosed(ContextClosedEvent event) {
		ApplicationContext context = event.getApplicationContext();
		if (context.getParent() != null) {
			return; // 자식 컨텍스트(예: 별도 포트의 actuator)는 제외
		}
		log.info("[{}] shutting down.", appName(context.getEnvironment()));
	}

	private void onFailed(ApplicationFailedEvent event) {
		String name = event.getApplicationContext() == null
			? UNKNOWN_APP : appName(event.getApplicationContext().getEnvironment());
		log.error("[{}] failed to start up! cause={}", name, rootCause(event.getException()));
	}

	private static String appName(Environment env) {
		return env.getProperty("spring.application.name", UNKNOWN_APP);
	}

	private static String profiles(Environment env) {
		String[] active = env.getActiveProfiles();
		return active.length > 0
			? Arrays.toString(active)
			: Arrays.toString(env.getDefaultProfiles()) + "(default)";
	}

	private static String rootCause(Throwable ex) {
		Throwable cause = ex;
		while (cause.getCause() != null && cause.getCause() != cause) {
			cause = cause.getCause();
		}
		return cause.getClass().getSimpleName() + ": " + cause.getMessage();
	}
}
