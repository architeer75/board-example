package com.example.board.service;

import com.example.base.domain.PagingVo;
import com.example.board.domain.ZipcodeSearchVo;
import com.example.board.domain.ZipcodeVo;

/**
 * ZipcodeService.java
 * @Description
 * <pre>
 *     도로명주소 검색 서비스 인터페이스 (TB_ZIPCODE)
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
 * </pre>
 */
public interface ZipcodeService {

	/**
	 * 도로명 + 건물번호 또는 동·리 + 지번으로 주소를 찾는다. 검색어 형식이 틀리면 400 ADDRESS_KEYWORD_INVALID
	 * @param searchVo 검색어와 페이지
	 * @return 주소 목록 한 페이지
	 */
	PagingVo<ZipcodeVo> searchAddresses(ZipcodeSearchVo searchVo);

	/**
	 * 도로명주소관리번호로 주소를 찾는다. 없으면 400 ADDRESS_NOT_FOUND (매월 다시 적재하면 없어질 수 있다)
	 * @param roadAddrMgtNo 도로명주소관리번호
	 * @return 주소
	 */
	ZipcodeVo getAddress(String roadAddrMgtNo);
}
