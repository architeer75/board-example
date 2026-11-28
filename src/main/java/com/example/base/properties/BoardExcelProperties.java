package com.example.base.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import com.example.base.utils.ExcelUtils;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * BoardExcelProperties.java
 * @Description
 * <pre>
 *     엑셀 다운로드/업로드 설정 (application.yml board.excel.*)
 *       - max-rows          : 한 번에 내려받을 수 있는 최대 행 수 (기본 100,000, 엑셀 시트 한도 1,048,575 이하)
 *                             초과하면 파일을 만들지 않고 400 EXCEL_ROW_LIMIT_EXCEEDED 로 응답한다.
 *       - upload.max-rows   : 엑셀 업로드로 한 번에 일괄 등록할 수 있는 최대 게시글 수 (기본 100)
 *                             초과하면 아무것도 등록하지 않고 400 EXCEL_UPLOAD_ROW_LIMIT_EXCEEDED 로 응답한다.
 *       - upload.batch-size : MyBatis Batch 로 모아 두었다가 DB 에 한 번에 보내는 행 수 (기본 10)
 *                             보낼 때마다 화면에 진행 상황(총 N개 중 M개)을 알린다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.10
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.10        iwlee               최초 생성
 * 2026.11.11        iwlee               엑셀 업로드 설정(upload.max-rows, upload.batch-size) 추가
 * 2026.11.26        iwlee               패키지 이동 (base.config → base.properties, config 에는 *Config 클래스만 둔다)
 * </pre>
 */
@Validated
@ConfigurationProperties(prefix = "board.excel")
public record BoardExcelProperties(
	@DefaultValue("100000") @Min(1) @Max(ExcelUtils.MAX_DATA_ROWS) int maxRows,
	@DefaultValue @Valid Upload upload) {

	/** 엑셀 업로드(게시글 일괄 등록) 설정 */
	public record Upload(
		@DefaultValue("100") @Min(1) @Max(10_000) int maxRows,
		@DefaultValue("10") @Min(1) @Max(1_000) int batchSize) {
	}
}
