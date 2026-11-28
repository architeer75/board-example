package com.example.base.mybatis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.apache.ibatis.session.ExecutorType;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.transaction.SpringManagedTransactionFactory;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.example.base.progress.ProgressListener;

/**
 * MyBatisBatchExecutorTest.java
 * @Description
 * <pre>
 *     MyBatis Batch 실행기 테스트 (DB 불필요, SqlSession 은 mock)
 *       - batchSize 건마다 flushStatements 하고 그때마다 진행 상황을 알리는지
 *       - 트랜잭션 밖에서는 실행하지 않는지
 * </pre>
 * @Author iwlee
 * @Since 2026.11.11
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.11        iwlee               최초 생성
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * </pre>
 */
class MyBatisBatchExecutorTest {

	private final SqlSession session = mock(SqlSession.class);
	private MyBatisBatchExecutor executor;

	@BeforeEach
	void setUp() {
		SqlSessionFactory factory = mock(SqlSessionFactory.class, RETURNS_DEEP_STUBS);
		when(factory.getConfiguration().getEnvironment().getTransactionFactory())
			.thenReturn(new SpringManagedTransactionFactory());
		when(factory.openSession(ExecutorType.BATCH)).thenReturn(session);
		executor = new MyBatisBatchExecutor(factory);
	}

	@AfterEach
	void tearDown() {
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.clearSynchronization();
		}
		TransactionSynchronizationManager.setActualTransactionActive(false);
	}

	/** {@code @Transactional} 메서드 안과 같은 상태로 만든다. */
	private static void beginTransaction() {
		TransactionSynchronizationManager.initSynchronization();
		TransactionSynchronizationManager.setActualTransactionActive(true);
	}

	@Test
	void batchSize_건마다_DB_로_보내고_그때마다_진행_상황을_알린다() {
		beginTransaction();
		List<Integer> handled = new ArrayList<>();
		List<String> progress = new ArrayList<>();

		int processed = executor.execute(List.of(1, 2, 3, 4, 5), 2, handled::add,
			(done, total) -> progress.add(done + "/" + total));

		assertEquals(5, processed);
		assertEquals(List.of(1, 2, 3, 4, 5), handled);
		assertEquals(List.of("0/5", "2/5", "4/5", "5/5"), progress, "시작(0) + 2건, 4건, 남은 1건");
		verify(session, times(3)).flushStatements();
		verify(session, never()).commit();
	}

	@Test
	void 트랜잭션_밖에서는_실행하지_않는다() {
		List<Integer> handled = new ArrayList<>();

		assertThrows(IllegalStateException.class,
			() -> executor.execute(List.of(1), 10, handled::add, ProgressListener.NONE));

		assertEquals(List.of(), handled);
	}
}
