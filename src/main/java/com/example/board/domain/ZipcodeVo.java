package com.example.board.domain;

import java.util.stream.Stream;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;

import com.fasterxml.jackson.annotation.JsonIgnore;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * ZipcodeVo.java
 * @Description
 * <pre>
 *     도로명주소 검색 결과 (TB_ZIPCODE)
 *       - 참고항목(roadAddrRef) : 도로명주소 뒤에 괄호로 붙이는 법정동·건물명 (예: "(세종로, 정부서울청사)")
 *         법정동은 동 지역만 붙인다. (읍·면 지역은 도로명주소에 이미 읍·면이 들어 있다)
 * </pre>
 * @Author iwlee
 * @Since 2026.11.12
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.12        iwlee               최초 생성
 * 2026.11.13        iwlee               deprecated StringUtils.endsWithAny → Strings.CS.endsWithAny
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * </pre>
 */
@Getter
@Setter
@NoArgsConstructor
@ToString
@Schema(description = "도로명주소")
public class ZipcodeVo {

	@Schema(description = "도로명주소관리번호 (회원 가입 시 이 값을 보낸다)", example = "11110119100006000000200000")
	private String roadAddrMgtNo;

	@Schema(description = "우편번호", example = "03171")
	private String zipcode;

	@Schema(description = "도로명주소", example = "서울특별시 종로구 세종대로 209")
	private String roadAddr;

	@Schema(description = "지번주소", example = "서울특별시 종로구 세종로 77-6")
	private String jibunAddr;

	@Schema(description = "건물명 (시군구용 건물명)", example = "정부서울청사")
	private String buildingName;

	@JsonIgnore
	private String legalEmdNm;

	@JsonIgnore
	private String legalRiNm;

	/**
	 * 도로명주소의 참고항목을 만든다. 동 지역의 법정동 이름과 건물명을 괄호로 묶는다. (읍·면은 넣지 않는다)
	 * @return 참고항목 (예: (세종로, 정부서울청사)), 없으면 null
	 */
	@Schema(description = "참고항목 (법정동, 건물명)", example = "(세종로, 정부서울청사)")
	public String getRoadAddrRef() {
		boolean dongArea = legalEmdNm != null && !Strings.CS.endsWithAny(legalEmdNm, "읍", "면");
		String dong = dongArea ? legalEmdNm : null;
		String ref = String.join(", ", Stream.of(dong, buildingName)
			.filter(StringUtils::isNotBlank).toList());
		return ref.isEmpty() ? null : "(" + ref + ")";
	}
}
