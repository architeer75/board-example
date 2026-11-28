package com.example.base.properties;

import java.nio.file.Path;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotNull;

/**
 * BoardFileProperties.java
 * @Description
 * <pre>
 *     첨부 파일 설정 (application.yml 의 board.file.*)
 *       - upload-dir : 첨부 파일 저장 루트 (프로파일별 지정)
 *       - max-size   : 파일 1개당 최대 크기 (기본 10MB)
 * </pre>
 * @Author iwlee
 * @Since 2026.11.07
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.07        iwlee               최초 생성
 * 2026.11.08        iwlee               크기 초과 메시지를 메시지소스(error.FILE_SIZE_EXCEEDED)로 이관
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * 2026.11.26        iwlee               크기 표기(toText)를 회원 사진 크기 한도와 같이 쓰도록 분리
 * 2026.11.26        iwlee               패키지 이동 (base.config → base.properties, config 에는 *Config 클래스만 둔다)
 * </pre>
 */
@Validated
@ConfigurationProperties(prefix = "board.file")
public record BoardFileProperties(
	@NotNull Path uploadDir,
	@DefaultValue("10MB") DataSize maxSize) {

	/**
	 * 첨부 파일 최대 크기를 사람이 읽는 표기로 만든다.
	 * 크기 초과 오류 메시지(error.FILE_SIZE_EXCEEDED)의 {@code {0}} 에 넣는다.
	 * @return 크기 표기 (예: 10MB, 512KB, 100B)
	 */
	public String maxSizeText() {
		return toText(maxSize);
	}

	/**
	 * 크기를 사람이 읽는 표기로 만든다. 나누어떨어지는 가장 큰 단위(MB, KB, B)를 쓴다.
	 * 회원 사진 크기 한도(BoardUserPhotoProperties)도 같은 표기를 쓴다.
	 * @param size 크기
	 * @return 크기 표기 (예: 10MB, 512KB, 100B)
	 */
	public static String toText(DataSize size) {
		long bytes = size.toBytes();
		if (bytes >= DataSize.ofMegabytes(1).toBytes() && bytes % DataSize.ofMegabytes(1).toBytes() == 0) {
			return size.toMegabytes() + "MB";
		}
		if (bytes >= DataSize.ofKilobytes(1).toBytes() && bytes % DataSize.ofKilobytes(1).toBytes() == 0) {
			return size.toKilobytes() + "KB";
		}
		return bytes + "B";
	}
}
