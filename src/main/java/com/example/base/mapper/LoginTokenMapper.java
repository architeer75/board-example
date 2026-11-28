package com.example.base.mapper;

import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.example.base.domain.LoginTokenVo;

/**
 * LoginTokenMapper.java
 * @Description
 * <pre>
 *     자동 로그인 토큰 MyBatis 매퍼 (SQL: sqlmap/{mysql,postgresql}/base/LoginTokenMapper.xml)
 * </pre>
 * @Author iwlee
 * @Since 2026.11.25
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.25        iwlee               최초 생성
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * 2026.11.27        iwlee               SQL 위치를 DB 별 폴더(sqlmap/{mysql,postgresql})로 변경
 * </pre>
 */
@Mapper
public interface LoginTokenMapper {

	/**
	 * 자동 로그인 토큰을 저장한다. (토큰은 해시만 저장한다)
	 * @param token 저장할 토큰 (시리즈, 사용자 ID, 토큰 해시, 만료·사용 일시, 접속 정보)
	 * @return 저장한 행 수
	 */
	int insertLoginToken(LoginTokenVo token);

	/**
	 * 시리즈로 토큰을 찾고 행을 잠근다. ({@code SELECT ... FOR UPDATE})
	 * 동시에 온 자동 로그인 요청이 차례로 처리되도록 잠근다.
	 * @param series 토큰 시리즈 (쿠키 앞부분)
	 * @return 토큰, 없으면 null
	 */
	LoginTokenVo selectLoginTokenForUpdate(@Param("series") String series);

	/**
	 * 시리즈로 토큰을 잠그지 않고 찾는다. (로그인할 때 이전 쿠키의 주인 확인용)
	 * @param series 토큰 시리즈 (쿠키 앞부분)
	 * @return 토큰, 없으면 null
	 */
	LoginTokenVo selectLoginToken(@Param("series") String series);

	/**
	 * 토큰을 새 값으로 바꾸고 만료 일시를 늘린다. 직전 토큰 해시는 PREV_TOKEN_HASH 로 옮긴다.
	 * @param token 바꿀 값 (시리즈, 새 토큰 해시, 교체·만료·사용 일시, 접속 정보)
	 * @return 바뀐 행 수
	 */
	int updateRotateLoginToken(LoginTokenVo token);

	/**
	 * 시리즈의 토큰을 지운다. (로그아웃, 만료, 다른 사용자의 쿠키)
	 * @param series 토큰 시리즈 (쿠키 앞부분)
	 * @return 지운 행 수
	 */
	int deleteLoginToken(@Param("series") String series);

	/**
	 * 사용자의 토큰을 모두 지운다. (쿠키 복제 의심, 계정이 정상이 아님, 비밀번호 변경)
	 * @param userId 사용자 ID
	 * @return 지운 행 수
	 */
	int deleteLoginTokensByUser(@Param("userId") String userId);

	/**
	 * 사용자의 만료된 토큰을 지운다. (새로 발급할 때 정리한다)
	 * @param userId 사용자 ID
	 * @param now 기준 시각 (애플리케이션 시각, 이보다 먼저 만료된 토큰을 지운다)
	 * @return 지운 행 수
	 */
	int deleteExpiredLoginTokens(@Param("userId") String userId, @Param("now") LocalDateTime now);
}
