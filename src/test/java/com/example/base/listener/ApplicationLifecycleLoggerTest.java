package com.example.base.listener;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.event.ApplicationFailedEvent;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.mock.env.MockEnvironment;

/**
 * ApplicationLifecycleLoggerTest.java
 * @Description
 * <pre>
 *     기동 완료 / 종료 / 기동 실패 로그 단위 테스트
 * </pre>
 * @Author iwlee
 * @Since 2026.11.08
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.08        iwlee               최초 생성
 * 2026.11.28        iwlee               기동 로그의 사용 DB(database) 항목을 기대 문자열에 반영
 * </pre>
 */
@ExtendWith(OutputCaptureExtension.class)
class ApplicationLifecycleLoggerTest {

	private final ApplicationLifecycleLogger listener = new ApplicationLifecycleLogger();

	@Test
	void 기동_완료_시_프로파일_포트_기동시간을_남긴다(CapturedOutput output) {
		GenericApplicationContext context = context();
		((MockEnvironment)context.getEnvironment()).setProperty("local.server.port", "8080");

		listener.onApplicationEvent(new ApplicationReadyEvent(
			new SpringApplication(), new String[0], context, Duration.ofMillis(1234)));

		assertTrue(output.getOut().contains(
			"[board] ready to process requests. profiles=[local](default), database=-, port=8080, startup=1234ms"));
	}

	@Test
	void 컨텍스트가_닫히면_종료_로그를_남긴다(CapturedOutput output) {
		GenericApplicationContext context = context();
		context.addApplicationListener(listener);
		context.refresh();

		context.close();

		assertTrue(output.getOut().contains("[board] shutting down."));
	}

	@Test
	void 컨텍스트가_만들어지기_전에_실패해도_근본_원인을_남긴다(CapturedOutput output) {
		Exception ex = new IllegalStateException("wrapper", new RuntimeException("DB 접속 실패"));

		listener.onApplicationEvent(new ApplicationFailedEvent(new SpringApplication(), new String[0], null, ex));

		assertTrue(output.getOut().contains(
			"[application] failed to start up! cause=RuntimeException: DB 접속 실패"));
	}

	private static GenericApplicationContext context() {
		MockEnvironment env = new MockEnvironment().withProperty("spring.application.name", "board");
		env.setDefaultProfiles("local");
		GenericApplicationContext context = new GenericApplicationContext();
		context.setEnvironment(env);
		return context;
	}
}
