package com.example.base.mybatis;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

import org.apache.ibatis.binding.MapperMethod;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.plugin.Interceptor;
import org.apache.ibatis.plugin.Intercepts;
import org.apache.ibatis.plugin.Invocation;
import org.apache.ibatis.plugin.Signature;
import org.springframework.stereotype.Component;

import com.example.base.domain.BaseVo;
import com.example.base.utils.SessionUtils;

/**
 * CommonColumnInterceptor.java
 * @Description
 * <pre>
 *     CUD 쿼리의 공통 컬럼(CREATED_BY, UPDATED_BY) 값 자동 주입 MyBatis 플러그인
 *       - INSERT / UPDATE / DELETE 는 모두 Executor.update 를 거치므로 여기서 한 번에 처리한다. (SELECT 는 대상 아님)
 *       - 쿼리 실행 직전에 파라미터의 createdBy, updatedBy 를 로그인 사용자 ID(UserSessionVo.userId)로 채운다.
 *           1) 파라미터가 BaseVo                      : vo.createdBy / vo.updatedBy
 *           2) @Param 여러 개(ParamMap)                : 값 중 BaseVo, BaseVo 컬렉션(foreach 다건 등록)에 1) 적용
 *                                                        + 맵 자체에 createdBy / updatedBy 키 추가
 *                                                        (예: updateXxx(@Param("id") Long id) 에서도 #{updatedBy} 사용 가능)
 *       - 로그인 사용자가 있으면 항상 덮어쓴다. (요청 값으로 등록자/수정자를 바꿀 수 없다)
 *       - 로그인 사용자가 없으면(로그인 처리 중, 배치 등) 아무것도 바꾸지 않는다.
 *         이때는 개발자가 직접 넣어야 하며, 빠뜨리면 CREATED_BY NOT NULL 제약에 걸린다.
 *       - mybatis-spring-boot-starter 가 Interceptor 빈을 SqlSessionFactory 에 자동 등록한다.
 *
 *     (참고) zipcode 애플리케이션은 컨트롤러에서 vo.setSession(userSessionVo) 를 직접 호출하고
 *            SQL 에서 #{session.userId} 를 썼다. 여기서는 그 호출을 없애고 SQL 도 #{createdBy} 로 단순화했다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.09
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.09        iwlee               최초 생성
 * 2026.11.12        iwlee               사용자 ID 를 로그인 ID(문자열)로 변경 (일련번호 USER_ID 제거)
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * </pre>
 */
@Component
@Intercepts(@Signature(type = Executor.class, method = "update", args = {MappedStatement.class, Object.class}))
public class CommonColumnInterceptor implements Interceptor {

	public static final String CREATED_BY = "createdBy";
	public static final String UPDATED_BY = "updatedBy";

	@Override
	public Object intercept(Invocation invocation) throws Throwable {
		Object parameter = invocation.getArgs()[1];
		SessionUtils.getUserId().ifPresent(userId -> fill(parameter, userId));
		return invocation.proceed();
	}

	/**
	 * 매퍼 파라미터의 공통 컬럼(createdBy, updatedBy)을 사용자 ID 로 채운다.
	 * 인터셉터가 SQL 실행 직전에 부르며, 테스트와 배치에서 직접 쓸 수 있도록 공개한다.
	 * @param parameter 매퍼 파라미터 (BaseVo, 그 목록, {@code @Param} 맵)
	 * @param userId 채울 사용자 ID
	 */
	public static void fill(Object parameter, String userId) {
		fill(parameter, userId, Collections.newSetFromMap(new IdentityHashMap<>()));
	}

	@SuppressWarnings("unchecked")
	private static void fill(Object parameter, String userId, Set<Object> visited) {
		if (parameter == null || !visited.add(parameter)) {
			return;
		}
		if (parameter instanceof BaseVo vo) {
			vo.setCreatedBy(userId);
			vo.setUpdatedBy(userId);
		} else if (parameter instanceof MapperMethod.ParamMap<?> paramMap) {
			// 같은 값이 param1 / 이름 / collection / list 등 여러 키로 들어 있으므로 visited 로 한 번만 처리한다.
			paramMap.values().forEach(value -> fill(value, userId, visited));
			((Map<String, Object>)paramMap).put(CREATED_BY, userId);
			((Map<String, Object>)paramMap).put(UPDATED_BY, userId);
		} else if (parameter instanceof Iterable<?> iterable) {
			iterable.forEach(value -> fill(value, userId, visited));
		} else if (parameter instanceof Object[] array) {
			for (Object value : array) {
				fill(value, userId, visited);
			}
		}
	}
}
