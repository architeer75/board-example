package com.example.base.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;

/**
 * BoardUserPhotoProperties.java
 * @Description
 * <pre>
 *     회원 사진 설정 (application.yml 의 board.user.photo.*)
 *       - max-size : 사진 파일 최대 크기 (기본 10MB, 넘으면 413 PHOTO_SIZE_EXCEEDED)
 *         사진도 multipart 로 올리므로 파일 1개 한도(spring.servlet.multipart.max-file-size = board.file.max-size)를
 *         먼저 거친다. 이 값을 그보다 크게 잡아도 그 한도를 넘는 파일은 413 FILE_SIZE_EXCEEDED 가 된다.
 *         TB_BOARD_USER.PHOTO 는 MEDIUMBLOB(최대 16MB)이므로 16MB 를 넘게 잡지 않는다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.28
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.28        iwlee               최초 생성
 * 2026.12.01        iwlee               주석의 메시지 key 갱신
 * </pre>
 */
@ConfigurationProperties(prefix = "board.user.photo")
public record BoardUserPhotoProperties(@DefaultValue("10MB") DataSize maxSize) {

	/**
	 * 사진 최대 크기를 사람이 읽는 표기로 만든다.
	 * 크기 초과 오류 메시지(error.photo.size)의 {@code {0}} 에 넣는다.
	 * @return 크기 표기 (예: 10MB)
	 */
	public String maxSizeText() {
		return BoardFileProperties.toText(maxSize);
	}
}
