package com.example.board.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;

import com.example.base.domain.PagingVo;
import com.example.base.exception.BusinessException;
import com.example.base.exception.ErrorCode;
import com.example.board.domain.ZipcodeKeyword;
import com.example.board.domain.ZipcodeSearchVo;
import com.example.board.domain.ZipcodeVo;
import com.example.board.mapper.ZipcodeMapper;
import com.example.board.service.ZipcodeService;

import lombok.RequiredArgsConstructor;

/**
 * ZipcodeServiceImpl.java
 * @Description
 * <pre>
 *     도로명주소 검색 서비스 구현
 *       - 검색어 해석 규칙은 ZipcodeKeyword, 검색 SQL 은 ZipcodeMapper.xml 참고
 *       - 건수가 0 이면 목록을 조회하지 않는다.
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
@Service
@RequiredArgsConstructor
public class ZipcodeServiceImpl implements ZipcodeService {

	private final ZipcodeMapper zipcodeMapper;

	@Override
	public PagingVo<ZipcodeVo> searchAddresses(ZipcodeSearchVo zipcodeSearchVo) {
		ZipcodeKeyword keyword = ZipcodeKeyword.parse(zipcodeSearchVo.getKeyword())
			.orElseThrow(() -> new BusinessException(ErrorCode.ADDRESS_KEYWORD_INVALID));

		long totalCount = zipcodeMapper.selectAddressesCnt(keyword);
		List<ZipcodeVo> content = totalCount == 0 ? List.of()
			: zipcodeMapper.selectAddresses(keyword, zipcodeSearchVo.getOffset(), zipcodeSearchVo.getSize());
		return new PagingVo<>(content, zipcodeSearchVo.getPage(), zipcodeSearchVo.getSize(), totalCount);
	}

	@Override
	public ZipcodeVo getAddress(String roadAddrMgtNo) {
		ZipcodeVo zipcodeVo = zipcodeMapper.selectAddress(roadAddrMgtNo);
		if (zipcodeVo == null) {
			throw new BusinessException(ErrorCode.ADDRESS_NOT_FOUND);
		}
		return zipcodeVo;
	}
}
