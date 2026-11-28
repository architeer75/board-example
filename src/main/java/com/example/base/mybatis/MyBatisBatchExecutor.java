package com.example.base.mybatis;

import java.util.List;
import java.util.function.Consumer;

import org.apache.ibatis.session.ExecutorType;
import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.example.base.progress.ProgressListener;

/**
 * MyBatisBatchExecutor.java
 * @Description
 * <pre>
 *     MyBatis Batch 모드(ExecutorType.BATCH) 실행기
 *       - 같은 SQL 을 여러 번 실행할 때 문장마다 DB 에 보내지 않고 JDBC Batch 로 모았다가 batchSize 건마다 한 번에 보낸다.
 *         (MySQL 은 rewriteBatchedStatements=true 이면 다건 INSERT 한 문장으로 바꿔 보낸다. application.yml 참고)
 *       - 모은 문장을 보낼 때마다(flushStatements) ProgressListener 로 진행 상황을 알린다.
 *       - 반드시 @Transactional 안에서 쓴다. 트랜잭션이 끝날 때 커밋되며, 도중에 실패하면 이미 보낸 문장도 모두 롤백된다.
 *
 *     주의
 *       - 한 트랜잭션 안에서 ExecutorType 을 바꿀 수 없다. Batch 를 쓰는 트랜잭션에서는 일반 매퍼(SIMPLE) 대신
 *         getMapper 로 얻은 매퍼만 쓴다. (섞으면 TransientDataAccessResourceException)
 *       - Batch 매퍼의 SELECT 는 그때까지 모은 문장을 먼저 보낸 뒤 실행된다.
 *       - 공통 컬럼(CREATED_BY 등)은 Batch 에서도 CommonColumnInterceptor 가 채운다.
 *       - SqlSessionTemplate 을 빈으로 등록하면 MyBatis 기본 SqlSessionTemplate(SIMPLE) 이 만들어지지 않으므로
 *         빈으로 노출하지 않고 이 클래스 안에서만 쓴다.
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
@Component
public class MyBatisBatchExecutor {

	private final SqlSessionTemplate batchSession;

	/**
	 * Batch 모드 SqlSession 을 쓰는 실행기를 만든다.
	 * @param sqlSessionFactory MyBatis 세션 팩토리
	 */
	public MyBatisBatchExecutor(SqlSessionFactory sqlSessionFactory) {
		this.batchSession = new SqlSessionTemplate(sqlSessionFactory, ExecutorType.BATCH);
	}

	/**
	 * Batch 모드 매퍼를 돌려준다. 현재 트랜잭션의 Batch SqlSession 을 쓴다.
	 * @param <M> 매퍼 타입
	 * @param mapperType 매퍼 인터페이스
	 * @return Batch 모드 매퍼 (호출은 쌓였다가 execute 의 batchSize 마다 DB 로 보낸다)
	 */
	public <M> M getMapper(Class<M> mapperType) {
		return batchSession.getMapper(mapperType);
	}

	/**
	 * items 를 한 건씩 action 으로 Batch 에 쌓고, batchSize 건마다(마지막은 남은 건수) DB 로 보낸다.
	 * 시작할 때 (0, 전체)를, 보낼 때마다 (보낸 건수, 전체)를 listener 에 알린다.
	 * @param <T> 항목 타입
	 * @param items 처리할 항목 목록
	 * @param batchSize 한 번에 DB 로 보낼 건수
	 * @param action 한 건을 Batch 에 쌓는 동작 (Batch 모드 매퍼 호출)
	 * @param listener 진행 상황을 받을 리스너
	 * @return 처리한 건수
	 */
	public <T> int execute(List<T> items, int batchSize, Consumer<? super T> action, ProgressListener listener) {
		if (!TransactionSynchronizationManager.isActualTransactionActive()) {
			throw new IllegalStateException("MyBatis Batch 는 트랜잭션(@Transactional) 안에서만 실행할 수 있습니다.");
		}
		if (batchSize < 1) {
			throw new IllegalArgumentException("batchSize 는 1 이상이어야 합니다: " + batchSize);
		}
		int total = items.size();
		listener.onProgress(0, total);
		int processed = 0;
		for (T item : items) {
			action.accept(item);
			processed++;
			if (processed % batchSize == 0 || processed == total) {
				batchSession.flushStatements();
				listener.onProgress(processed, total);
			}
		}
		return processed;
	}
}
