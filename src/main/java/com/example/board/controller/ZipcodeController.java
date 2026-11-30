package com.example.board.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.base.domain.ApiResponse;
import com.example.base.domain.PagingVo;
import com.example.board.domain.ZipcodeSearchVo;
import com.example.board.domain.ZipcodeVo;
import com.example.board.service.ZipcodeService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * ZipcodeController.java
 * @Description
 * <pre>
 *     도로명주소 검색 컨트롤러 (회원 가입 화면의 주소 검색 팝업)
 *       - 회원 가입 전에 쓰므로 로그인 없이 호출한다. (SecurityConfig.PUBLIC_API)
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
 * </pre>
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/zipcode/v1")
@Tag(name = "Zipcode Controller", description = "도로명주소(우편번호) 검색 컨트롤러다. 로그인 없이 호출한다.")
public class ZipcodeController {

	private final ZipcodeService zipcodeService;

	/**
	 * 도로명주소를 검색한다. 도로명 + 건물번호 또는 동·리 + 지번으로 찾고, 앞에 시도·시군구를 붙여 좁힐 수 있다.
	 * @param zipcodeSearchVo 검색어와 페이지
	 * @return 주소 목록 한 페이지
	 */
	@GetMapping("/addresses")
	@Operation(summary = "03-01. 도로명주소 검색",
		description = "도로명 + 건물번호(예: 세종대로 209) 또는 동·리 + 지번(예: 세종로 77-6, 청운동 산 1-1)으로 찾는다. "
			+ "앞에 시도·시군구를 붙여 좁힐 수 있다(예: 종로구 세종대로 209). 번호를 빼면 그 도로·동의 모든 건물이다. "
			+ "시도·시군구·도로명·건물번호 순으로 정렬한다. 형식이 틀리면 400 ADDRESS_KEYWORD_INVALID")
	public ApiResponse<PagingVo<ZipcodeVo>> searchAddresses(@Valid ZipcodeSearchVo zipcodeSearchVo) {
		return ApiResponse.ok(zipcodeService.searchAddresses(zipcodeSearchVo));
	}
}
