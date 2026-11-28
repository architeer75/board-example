package com.example.board.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.example.board.domain.ZipcodeKeyword;
import com.example.board.domain.ZipcodeVo;

/**
 * ZipcodeMapper.java
 * @Description
 * <pre>
 *     도로명주소 MyBatis 매퍼 (SQL: sqlmap/{mysql,postgresql}/board/ZipcodeMapper.xml)
 * </pre>
 * @Author iwlee
 * @Since 2026.11.12
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.12        iwlee               최초 생성
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * 2026.11.27        iwlee               SQL 위치를 DB 별 폴더(sqlmap/{mysql,postgresql})로 변경
 * </pre>
 */
@Mapper
public interface ZipcodeMapper {

	/**
	 * 해석한 검색어로 도로명주소를 한 페이지 조회한다.
	 * @param keyword 해석한 검색어 (지역, 도로명·동, 번호)
	 * @param offset 시작 위치
	 * @param size 페이지 크기
	 * @return 주소 목록
	 */
	List<ZipcodeVo> selectAddresses(@Param("q") ZipcodeKeyword keyword, @Param("offset") int offset,
		@Param("size") int size);

	/**
	 * 해석한 검색어에 맞는 주소 수를 센다.
	 * @param keyword 해석한 검색어
	 * @return 주소 수
	 */
	long selectAddressesCnt(@Param("q") ZipcodeKeyword keyword);

	/**
	 * 도로명주소관리번호로 주소 한 건을 조회한다. (회원 가입·개인정보 수정에서 고른 주소 확인)
	 * @param roadAddrMgtNo 도로명주소관리번호
	 * @return 주소, 없으면 null
	 */
	ZipcodeVo selectAddress(@Param("roadAddrMgtNo") String roadAddrMgtNo);
}
