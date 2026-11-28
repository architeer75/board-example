package com.example.board.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.example.board.domain.AdminSearchVo;
import com.example.board.domain.AdminUpdateVo;
import com.example.board.domain.AdminVo;

/**
 * AdminMapper.java
 * @Description
 * <pre>
 *     [어드민] 사용자 관리 MyBatis 매퍼 (SQL: sqlmap/{mysql,postgresql}/board/AdminMapper.xml)
 * </pre>
 * @Author iwlee
 * @Since 2026.11.25
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.25        iwlee               최초 생성
 * 2026.11.25        iwlee               사용자 삭제 제거 (탈퇴 상태로 로그인을 막는다)
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * 2026.11.27        iwlee               SQL 위치를 DB 별 폴더(sqlmap/{mysql,postgresql})로 변경
 * </pre>
 */
@Mapper
public interface AdminMapper {

	/**
	 * [어드민] 검색 조건·정렬·페이지로 사용자 목록을 조회한다.
	 * @param searchVo 검색 조건
	 * @return 사용자 목록 (한 페이지)
	 */
	List<AdminVo> selectUsers(AdminSearchVo searchVo);

	/**
	 * [어드민] 검색 조건에 맞는 사용자 수를 센다.
	 * @param searchVo 검색 조건 (정렬·페이지는 쓰지 않는다)
	 * @return 사용자 수
	 */
	long selectUsersCnt(AdminSearchVo searchVo);

	/**
	 * [어드민] 사용자 상세 정보를 조회한다. 사용자 ID(= 로그인 ID)는 대소문자 구분 없이 찾는다.
	 * @param userId 사용자 ID
	 * @return 사용자 정보, 없으면 null
	 */
	AdminVo selectUser(@Param("userId") String userId);

	/**
	 * [어드민] 사용자의 권한·상태를 바꾼다.
	 * @param user 바꿀 값 (사용자 ID, 권한, 상태, 로그인 실패 횟수 초기화 여부)
	 * @return 바뀐 행 수
	 */
	int updateUser(AdminUpdateVo user);

	/**
	 * [어드민] 잠긴(LOCKED) 사용자만 정상(ACTIVE)으로 바꾸고 로그인 실패 횟수를 0 으로 돌린다.
	 * @param userId 사용자 ID
	 * @return 바뀐 행 수 (잠긴 사용자가 아니면 0)
	 */
	int unlockUser(@Param("userId") String userId);
}
