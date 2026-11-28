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
 * @Since 2026.11.12
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.12        iwlee               최초 생성
 * </pre>
 */
@Service
@RequiredArgsConstructor
public class ZipcodeServiceImpl implements ZipcodeService {

	private final ZipcodeMapper zipcodeMapper;

	@Override
	public PagingVo<ZipcodeVo> searchAddresses(ZipcodeSearchVo searchVo) {
		ZipcodeKeyword keyword = ZipcodeKeyword.parse(searchVo.getKeyword())
			.orElseThrow(() -> new BusinessException(ErrorCode.ADDRESS_KEYWORD_INVALID));

		long totalCount = zipcodeMapper.selectAddressesCnt(keyword);
		List<ZipcodeVo> content = totalCount == 0 ? List.of()
			: zipcodeMapper.selectAddresses(keyword, searchVo.getOffset(), searchVo.getSize());
		return new PagingVo<>(content, searchVo.getPage(), searchVo.getSize(), totalCount);
	}

	@Override
	public ZipcodeVo getAddress(String roadAddrMgtNo) {
		ZipcodeVo address = zipcodeMapper.selectAddress(roadAddrMgtNo);
		if (address == null) {
			throw new BusinessException(ErrorCode.ADDRESS_NOT_FOUND);
		}
		return address;
	}
}
