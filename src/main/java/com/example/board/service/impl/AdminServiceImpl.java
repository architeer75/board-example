package com.example.board.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.example.base.domain.LoginUserVo;
import com.example.base.domain.PagingVo;
import com.example.base.exception.BusinessException;
import com.example.base.exception.ErrorCode;
import com.example.base.utils.SessionUtils;
import com.example.board.domain.AdminSearchVo;
import com.example.board.domain.AdminUpdateVo;
import com.example.board.domain.AdminVo;
import com.example.board.mapper.AdminMapper;
import com.example.board.service.AdminService;
import com.example.board.service.UserService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * AdminServiceImpl.java
 * @Description
 * <pre>
 *     [어드민] 사용자 관리 서비스 구현
 *       - 관리자는 자기 자신의 권한·상태를 바꿀 수 없다. (관리자가 한 명도 남지 않는 일을 막는다)
 *       - 정상이 아닌 계정을 정상(ACTIVE)으로 바꾸면 로그인 실패 횟수도 0 으로 돌린다. (바로 다시 잠기지 않도록)
 *       - 사용자 삭제 기능은 두지 않는다. 회원 정보는 작성한 글·댓글의 작성자이기도 하므로 지우지 않고,
 *         로그인을 막을 때는 상태를 탈퇴(WITHDRAWN)로 바꾼다.
 *       - 바뀐 권한·상태는 대상 사용자가 다음에 로그인할 때 반영된다. (이미 로그인한 세션은 로그아웃·만료될 때까지 유지)
 *       - 사진 변경·되돌리기는 회원 서비스(UserService)의 같은 기능을 쓴다. (검증·저장 규칙을 한 곳에 둔다)
 * </pre>
 * @Author iwlee
 * @Since 2026.11.28
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.28        iwlee               최초 생성
 * 2026.11.30        iwlee               XxxVo 타입 파라미터 이름을 xxxVo 로 통일
 * 2026.11.30        iwlee               XxxVo 타입 지역 변수 이름을 xxxVo 로 통일
 * </pre>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminServiceImpl implements AdminService {

	private final AdminMapper adminMapper;
	private final UserService userService;

	@Override
	@Transactional(readOnly = true)
	public PagingVo<AdminVo> getUsers(AdminSearchVo adminSearchVo) {
		List<AdminVo> users = adminMapper.selectUsers(adminSearchVo);
		long totalCount = adminMapper.selectUsersCnt(adminSearchVo);
		return new PagingVo<>(users, adminSearchVo.getPage(), adminSearchVo.getSize(), totalCount);
	}

	@Override
	@Transactional(readOnly = true)
	public AdminVo getUser(String userId) {
		return findUser(userId);
	}

	@Override
	@Transactional
	public AdminVo updateUser(String userId, AdminUpdateVo adminUpdateVo) {
		AdminVo adminVo = findUser(userId);
		checkNotSelf(adminVo.getUserId());

		adminUpdateVo.setUserId(adminVo.getUserId());
		adminUpdateVo.setResetLoginFail(LoginUserVo.STATUS_ACTIVE.equals(adminUpdateVo.getUserStatus())
			&& !LoginUserVo.STATUS_ACTIVE.equals(adminVo.getUserStatus()));
		adminMapper.updateUser(adminUpdateVo);
		log.info("[어드민] 사용자 변경 [{}] 권한 {} → {}, 상태 {} → {}", adminVo.getUserId(),
			adminVo.getUserRole(), adminUpdateVo.getUserRole(), adminVo.getUserStatus(), adminUpdateVo.getUserStatus());
		return findUser(adminVo.getUserId());
	}

	@Override
	@Transactional
	public AdminVo unlockUser(String userId) {
		AdminVo adminVo = findUser(userId);
		if (adminMapper.unlockUser(adminVo.getUserId()) == 0) {
			throw new BusinessException(ErrorCode.USER_NOT_LOCKED);
		}
		log.info("[어드민] 잠금 해제 [{}]", adminVo.getUserId());
		return findUser(adminVo.getUserId());
	}

	@Override
	@Transactional
	public AdminVo changeUserPhoto(String userId, MultipartFile photo) {
		AdminVo adminVo = findUser(userId);
		userService.changePhoto(adminVo.getUserId(), photo);
		log.info("[어드민] 사진 변경 [{}]", adminVo.getUserId());
		return findUser(adminVo.getUserId());
	}

	@Override
	@Transactional
	public AdminVo resetUserPhoto(String userId) {
		AdminVo adminVo = findUser(userId);
		userService.resetPhoto(adminVo.getUserId());
		log.info("[어드민] 사진을 기본 사진으로 되돌림 [{}]", adminVo.getUserId());
		return findUser(adminVo.getUserId());
	}

	private AdminVo findUser(String userId) {
		AdminVo adminVo = adminMapper.selectUser(userId);
		if (adminVo == null) {
			throw new BusinessException(ErrorCode.USER_NOT_FOUND);
		}
		return adminVo;
	}

	/** 사용자 ID 는 대소문자를 구분하지 않는다. */
	private void checkNotSelf(String userId) {
		if (SessionUtils.getUserId().map(userId::equalsIgnoreCase).orElse(false)) {
			throw new BusinessException(ErrorCode.ADMIN_SELF_CHANGE_NOT_ALLOWED);
		}
	}
}
