package com.example.base.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.example.base.domain.LoginUserVo;

/**
 * AuthMapper.java
 * @Description
 * <pre>
 *     로그인 MyBatis 매퍼 (SQL: sqlmap/{mysql,postgresql}/base/AuthMapper.xml)
 * </pre>
 * @Author iwlee
 * @Since 2026.11.09
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.09        iwlee               최초 생성
 * 2026.11.09        iwlee               com.example.auth 패키지를 com.example.base 로 통합
 * 2026.11.12        iwlee               사용자 ID 를 로그인 ID(문자열)로 변경 (일련번호 USER_ID 제거)
 * 2026.11.25        iwlee               연속 로그인 실패 시 계정 잠금 추가
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * 2026.11.27        iwlee               SQL 위치를 DB 별 폴더(sqlmap/{mysql,postgresql})로 변경
 * </pre>
 */
@Mapper
public interface AuthMapper {

	/**
	 * 로그인할 사용자를 조회한다. 사용자 ID(= 로그인 ID)는 대소문자 구분 없이 찾는다.
	 * @param userId 사용자 ID
	 * @return 로그인 검증에 쓸 사용자 정보 (비밀번호 해시 포함), 없으면 null
	 */
	LoginUserVo selectLoginUser(@Param("userId") String userId);

	/**
	 * 로그인 성공을 기록한다. 마지막 로그인 일시를 바꾸고 연속 실패 횟수를 0 으로 돌린다.
	 * @param userId 사용자 ID
	 * @return 바뀐 행 수
	 */
	int updateLoginSuccess(@Param("userId") String userId);

	/**
	 * 비밀번호 불일치를 기록한다. 연속 실패 횟수를 올리고, maxLoginFail 회에 이르면 정상(ACTIVE) 계정을 잠근다(LOCKED).
	 * @param userId 사용자 ID
	 * @param maxLoginFail 잠금 기준 횟수 (0 이면 잠그지 않는다, board.auth.max-login-fail)
	 * @return 바뀐 행 수
	 */
	int updateLoginFail(@Param("userId") String userId, @Param("maxLoginFail") int maxLoginFail);
}
