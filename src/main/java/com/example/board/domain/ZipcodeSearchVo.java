package com.example.board.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * ZipcodeSearchVo.java
 * @Description
 * <pre>
 *     도로명주소 검색 요청 VO (쿼리 파라미터)
 *       - keyword 는 '도로명 + 건물번호' 또는 '동·리 + 지번' 형식이다. 앞에 시도·시군구를 붙여 좁힐 수 있다.
 *         예: 세종대로 209, 테헤란로 138, 종로구 세종대로 209, 세종로 77-6, 청운동 산 1-1
 *       - 해석 결과는 ZipcodeKeyword 로 따로 만든다. (요청 값으로 해석 결과를 바꿀 수 없도록 분리)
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
@Getter
@Setter
@NoArgsConstructor
@ToString
@Schema(description = "도로명주소 검색 조건")
public class ZipcodeSearchVo {

	@NotBlank
	@Size(max = 50, message = "{valid.size.max}")
	@Schema(description = "검색어 (도로명 + 건물번호 또는 동·리 + 지번)", example = "세종대로 209")
	private String keyword;

	@Min(1)
	@Max(1000)
	@Schema(description = "페이지 (1부터)", example = "1")
	private int page = 1;

	@Min(1)
	@Max(50)
	@Schema(description = "페이지 크기 (최대 50)", example = "10")
	private int size = 10;

	/**
	 * 페이지의 시작 위치를 계산한다. (SQL LIMIT 의 OFFSET)
	 * @return (page - 1) * size
	 */
	public int getOffset() {
		return (page - 1) * size;
	}
}
