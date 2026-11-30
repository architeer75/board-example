package com.example.board.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.example.base.domain.UserSessionVo;
import com.example.base.exception.BusinessException;
import com.example.base.exception.ErrorCode;
import com.example.board.domain.AdminSearchVo;
import com.example.board.domain.AdminUpdateVo;
import com.example.board.domain.AdminVo;
import com.example.board.mapper.AdminMapper;
import com.example.board.service.UserService;

/**
 * AdminServiceImplTest.java
 * @Description
 * <pre>
 *     [어드민] 사용자 관리 업무 규칙 단위 테스트 (DB 불필요)
 * </pre>
 * @Author iwlee
 * @Since 2026.11.28
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.28        iwlee               최초 생성
 * 2026.11.30        iwlee               XxxVo 타입 지역 변수 이름을 xxxVo 로 통일
 * </pre>
 */
@ExtendWith(MockitoExtension.class)
class AdminServiceImplTest {

	private static final String ADMIN_ID = "system";

	@Mock
	private AdminMapper adminMapper;

	@Mock
	private UserService userService;

	private AdminServiceImpl adminService;

	@BeforeEach
	void setUp() {
		adminService = new AdminServiceImpl(adminMapper, userService);
		UserSessionVo userSessionVo = UserSessionVo.builder()
			.userId(ADMIN_ID)
			.userRole(UserSessionVo.ROLE_ADMIN)
			.build();
		SecurityContextHolder.getContext().setAuthentication(
			UsernamePasswordAuthenticationToken.authenticated(userSessionVo, null, List.of()));
	}

	@AfterEach
	void tearDown() {
		SecurityContextHolder.clearContext();
	}

	private static AdminVo user(String userId, String status) {
		AdminVo adminVo = new AdminVo();
		adminVo.setUserId(userId);
		adminVo.setUserRole("USER");
		adminVo.setUserStatus(status);
		return adminVo;
	}

	private static AdminUpdateVo update(String role, String status) {
		AdminUpdateVo adminUpdateVo = new AdminUpdateVo();
		adminUpdateVo.setUserRole(role);
		adminUpdateVo.setUserStatus(status);
		return adminUpdateVo;
	}

	private static ErrorCode errorCodeOf(Runnable action) {
		return assertThrows(BusinessException.class, action::run).getErrorCode();
	}

	@Test
	void 검색_조건의_빈_값은_조건_없음으로_본다() {
		AdminSearchVo adminSearchVo = new AdminSearchVo();
		adminSearchVo.setUserId("  ");
		adminSearchVo.setUserName("");
		adminSearchVo.setEmail(" ");
		adminSearchVo.setUserRole("");
		adminSearchVo.setUserStatus(" ");

		assertNull(adminSearchVo.getUserId());
		assertNull(adminSearchVo.getUserName());
		assertNull(adminSearchVo.getEmail());
		assertNull(adminSearchVo.getUserRole());
		assertNull(adminSearchVo.getUserStatus());
	}

	@Test
	void 정렬_조건을_생략하거나_비우면_가입일_내림차순이다() {
		AdminSearchVo adminSearchVo = new AdminSearchVo();
		assertEquals("createdAt", adminSearchVo.getSort());
		assertEquals("desc", adminSearchVo.getOrder());

		adminSearchVo.setSort("");
		adminSearchVo.setOrder(" ");
		assertEquals(AdminSearchVo.DEFAULT_SORT, adminSearchVo.getSort());
		assertEquals(AdminSearchVo.DEFAULT_ORDER, adminSearchVo.getOrder());
	}

	@Test
	void 없는_사용자는_찾을_수_없다() {
		when(adminMapper.selectUser("nobody")).thenReturn(null);

		assertEquals(ErrorCode.USER_NOT_FOUND, errorCodeOf(() -> adminService.getUser("nobody")));
	}

	@Test
	void 자기_자신의_권한과_상태는_바꿀_수_없다() {
		// 사용자 ID 는 대소문자를 구분하지 않는다.
		when(adminMapper.selectUser("SYSTEM")).thenReturn(user(ADMIN_ID, "ACTIVE"));

		assertEquals(ErrorCode.ADMIN_SELF_CHANGE_NOT_ALLOWED,
			errorCodeOf(() -> adminService.updateUser("SYSTEM", update("USER", "ACTIVE"))));
		verify(adminMapper, never()).updateUser(any());
	}

	@Test
	void 잠긴_사용자를_정상으로_바꾸면_로그인_실패_횟수를_초기화한다() {
		when(adminMapper.selectUser("bear83")).thenReturn(user("bear83", "LOCKED"));

		adminService.updateUser("bear83", update("USER", "ACTIVE"));

		ArgumentCaptor<AdminUpdateVo> captor = ArgumentCaptor.forClass(AdminUpdateVo.class);
		verify(adminMapper).updateUser(captor.capture());
		assertEquals("bear83", captor.getValue().getUserId());
		assertTrue(captor.getValue().isResetLoginFail());
	}

	@Test
	void 정상_사용자의_권한만_바꾸면_로그인_실패_횟수는_그대로_둔다() {
		when(adminMapper.selectUser("bear83")).thenReturn(user("bear83", "ACTIVE"));

		adminService.updateUser("bear83", update("ADMIN", "ACTIVE"));

		ArgumentCaptor<AdminUpdateVo> captor = ArgumentCaptor.forClass(AdminUpdateVo.class);
		verify(adminMapper).updateUser(captor.capture());
		assertFalse(captor.getValue().isResetLoginFail());
	}

	@Test
	void 잠기지_않은_사용자는_잠금_해제할_수_없다() {
		when(adminMapper.selectUser("bear83")).thenReturn(user("bear83", "ACTIVE"));
		when(adminMapper.unlockUser("bear83")).thenReturn(0);

		assertEquals(ErrorCode.USER_NOT_LOCKED, errorCodeOf(() -> adminService.unlockUser("bear83")));
	}

	@Test
	void 자기_자신의_사진도_기본_사진으로_되돌릴_수_있다() {
		when(adminMapper.selectUser(ADMIN_ID)).thenReturn(user(ADMIN_ID, "ACTIVE"));

		adminService.resetUserPhoto(ADMIN_ID);

		verify(userService).resetPhoto(ADMIN_ID);
	}

	@Test
	void 없는_사용자의_사진은_바꿀_수_없다() {
		assertEquals(ErrorCode.USER_NOT_FOUND, errorCodeOf(() -> adminService.resetUserPhoto("nobody")));

		verify(userService, never()).resetPhoto(any());
	}
}
