package com.example.base.mybatis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.apache.ibatis.binding.MapperMethod;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.plugin.Invocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.example.base.domain.UserSessionVo;
import com.example.board.domain.BoardCommentVo;
import com.example.board.domain.BoardPostVo;

/**
 * CommonColumnInterceptorTest.java
 * @Description
 * <pre>
 *     공통 컬럼(createdBy, updatedBy) 자동 채움 MyBatis 인터셉터 단위 테스트
 *       - 로그인 사용자가 있으면 INSERT/UPDATE 파라미터(BaseVo, 목록, 배열, @Param 맵)에 사용자 ID 를 채운다.
 *       - 로그인 사용자가 없으면(배치 등) 채우지 않는다.
 * </pre>
 * @Author iwlee
 * @Since 2026.12.01
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.12.01        iwlee               최초 생성
 * </pre>
 */
class CommonColumnInterceptorTest {

	private static final String USER_ID = "user1";

	private final CommonColumnInterceptor interceptor = new CommonColumnInterceptor();

	@AfterEach
	void clearContext() {
		SecurityContextHolder.clearContext();
	}

	private static void login() {
		UserSessionVo userSessionVo = UserSessionVo.builder().userId(USER_ID).build();
		SecurityContextHolder.getContext().setAuthentication(
			UsernamePasswordAuthenticationToken.authenticated(userSessionVo, null, List.of()));
	}

	private static Invocation invocation(Executor executor, Object parameter) throws NoSuchMethodException {
		return new Invocation(executor, Executor.class.getMethod("update", MappedStatement.class, Object.class),
			new Object[] {mock(MappedStatement.class), parameter});
	}

	@Test
	void 로그인_사용자_ID_를_채우고_SQL_을_실행한다() throws Throwable {
		login();
		Executor executor = mock(Executor.class);
		when(executor.update(any(), any())).thenReturn(1);
		BoardPostVo boardPostVo = new BoardPostVo();

		assertEquals(1, interceptor.intercept(invocation(executor, boardPostVo)));

		assertEquals(USER_ID, boardPostVo.getCreatedBy());
		assertEquals(USER_ID, boardPostVo.getUpdatedBy());
		verify(executor).update(any(), any());
	}

	@Test
	void 로그인_사용자가_없으면_채우지_않는다() throws Throwable {
		BoardPostVo boardPostVo = new BoardPostVo();

		interceptor.intercept(invocation(mock(Executor.class), boardPostVo));

		assertNull(boardPostVo.getCreatedBy());
		assertNull(boardPostVo.getUpdatedBy());
	}

	@Test
	void Param_맵은_안의_값과_맵_자체에_채운다() {
		BoardPostVo boardPostVo = new BoardPostVo();
		List<BoardCommentVo> comments = List.of(new BoardCommentVo(), new BoardCommentVo());
		MapperMethod.ParamMap<Object> paramMap = new MapperMethod.ParamMap<>();
		paramMap.put("post", boardPostVo);
		paramMap.put("param1", boardPostVo);
		paramMap.put("comments", comments);
		paramMap.put("ids", new Object[] {1L, new BoardCommentVo()});
		paramMap.put("nothing", null);

		CommonColumnInterceptor.fill(paramMap, USER_ID);

		assertEquals(USER_ID, boardPostVo.getCreatedBy());
		comments.forEach(comment -> assertEquals(USER_ID, comment.getUpdatedBy()));
		assertEquals(USER_ID, ((BoardCommentVo)((Object[])paramMap.get("ids"))[1]).getCreatedBy());
		assertEquals(USER_ID, paramMap.get(CommonColumnInterceptor.CREATED_BY));
		assertEquals(USER_ID, paramMap.get(CommonColumnInterceptor.UPDATED_BY));
	}

	@Test
	void BaseVo_가_아닌_파라미터는_그대로_둔다() {
		CommonColumnInterceptor.fill(null, USER_ID);
		CommonColumnInterceptor.fill("text", USER_ID);
		CommonColumnInterceptor.fill(1L, USER_ID);
	}
}
