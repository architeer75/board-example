package com.example.base.utils;

import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;

/**
 * FileNameUtils.java
 * @Description
 * <pre>
 *     업로드 파일 이름 유틸리티
 *       - safeName : 브라우저가 보낸 원본 파일 이름에서 경로를 떼고, 빈 이름·너무 긴 이름을 정리한다.
 *       - extension : 저장 파일 이름에 붙일 확장자 (영문·숫자만, 경로 조작 문자가 섞이면 버린다)
 *     원본 이름은 화면 표시·다운로드 이름으로만 쓰고, 서버에 저장하는 파일 이름은 따로 만든다. (BoardFileStorage)
 * </pre>
 * @Author iwlee
 * @Since 2026.12.01
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.12.01        iwlee               최초 생성 (BoardFileStorage 에서 분리)
 * </pre>
 */
public final class FileNameUtils {

	/** 이름이 비어 있을 때 쓰는 이름 */
	public static final String UNNAMED = "unnamed";

	/** 확장자로 받는 형식 (영문·숫자 1~20자). 점·슬래시·공백 등이 섞인 확장자는 버린다. */
	private static final Pattern SAFE_EXT = Pattern.compile("^[A-Za-z0-9]{1,20}$");

	private FileNameUtils() {
	}

	/**
	 * 원본 파일 이름을 정리한다.
	 *   - 일부 브라우저(구형 IE 등)가 보내는 전체 경로(C:\docs\a.txt)에서 파일 이름만 남긴다. (\ 와 / 모두)
	 *   - 앞뒤 공백을 없애고, 비어 있으면 {@code unnamed}(UNNAMED) 를 쓴다.
	 *   - maxLength 를 넘으면 뒤를 자른다. (DB 컬럼 길이)
	 * @param originalName 원본 파일 이름 (null 가능)
	 * @param maxLength 최대 길이
	 * @return 정리한 파일 이름
	 */
	public static String safeName(String originalName, int maxLength) {
		String name = StringUtils.defaultString(originalName).replace('\\', '/');
		name = StringUtils.substringAfterLast("/" + name, "/").strip();
		if (name.isEmpty()) {
			name = UNNAMED;
		}
		return StringUtils.truncate(name, maxLength);
	}

	/**
	 * 파일 이름의 확장자를 꺼낸다. (마지막 점 뒤, 점은 빼고 대소문자는 그대로)
	 * 확장자가 없거나(점이 없음, ".bashrc" 처럼 점으로 시작, 점으로 끝남) 안전한 형식이 아니면 null 이다.
	 * @param fileName 파일 이름
	 * @return 확장자 (예: "pdf"), 없거나 안전하지 않으면 null
	 */
	public static String extension(String fileName) {
		if (fileName == null) {
			return null;
		}
		int dot = fileName.lastIndexOf('.');
		if (dot <= 0 || dot == fileName.length() - 1) {
			return null;
		}
		String ext = fileName.substring(dot + 1);
		return SAFE_EXT.matcher(ext).matches() ? ext : null;
	}
}
