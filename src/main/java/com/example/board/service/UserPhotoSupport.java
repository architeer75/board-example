package com.example.board.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import org.apache.commons.lang3.StringUtils;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import com.example.base.exception.BusinessException;
import com.example.base.exception.ErrorCode;
import com.example.base.properties.BoardUserPhotoProperties;

/**
 * UserPhotoSupport.java
 * @Description
 * <pre>
 *     회원 사진(TB_BOARD_USER.PHOTO, MEDIUMBLOB) 도우미
 *       - 기본 사진 : 사진을 올리지 않은 회원에게 넣는 사람 실루엣 그림 (classpath:image/default-photo.png)
 *         화면(src/frontend/src/assets/images/default-photo.png)도 같은 파일을 쓴다. (src/frontend/tools/make_default_photo.py)
 *       - 올린 사진 검증 : 크기(board.user.photo.max-size) → 확장자(.png / .jpg / .jpeg) → 내용(파일 앞부분의 시그니처)
 *         → 이미지로 읽히는지(ImageIO 로 가로·세로 크기만 읽는다) 순서로 검사한다.
 *         확장자와 브라우저가 보낸 Content-Type 은 사용자가 마음대로 바꿀 수 있으므로 내용까지 확인한다.
 *         그림 전체를 풀지(decode) 않으므로 큰 사진도 메모리를 많이 쓰지 않는다.
 *       - 사진 형식은 따로 저장하지 않고 내려줄 때 시그니처로 Content-Type(image/png, image/jpeg)을 정한다.
 *       - 크기를 줄이거나 자르지 않고 올린 파일 그대로 저장한다. 증명 사진 비율(3:4)로 보여 주는 것은 화면이 한다.
 * </pre>
 * @Author iwlee
 * @Since 2026.11.28
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.28        iwlee               최초 생성
 * 2026.12.02        iwlee               화면 소스 경로 변경 (frontend → src/frontend)
 * </pre>
 */
@Component
public class UserPhotoSupport {

	/** 기본 사진 (classpath 경로) */
	public static final String DEFAULT_PHOTO = "image/default-photo.png";

	/** 올릴 수 있는 확장자 (소문자) */
	private static final Set<String> EXTENSIONS = Set.of("png", "jpg", "jpeg");

	/** PNG 시그니처 : 89 50 4E 47 0D 0A 1A 0A */
	private static final byte[] PNG_SIGNATURE = {(byte)0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

	/** JPEG 시그니처 : FF D8 FF (SOI 마커 + 다음 마커의 시작) */
	private static final byte[] JPEG_SIGNATURE = {(byte)0xFF, (byte)0xD8, (byte)0xFF};

	private final BoardUserPhotoProperties photoProperties;
	private final byte[] defaultPhoto;

	/**
	 * 기본 사진 파일을 읽어 둔다. 파일이 없으면 애플리케이션이 기동하지 않는다. (가입할 수 없으므로)
	 * @param photoProperties 회원 사진 설정
	 */
	public UserPhotoSupport(BoardUserPhotoProperties photoProperties) {
		this.photoProperties = photoProperties;
		try (InputStream in = new ClassPathResource(DEFAULT_PHOTO).getInputStream()) {
			this.defaultPhoto = in.readAllBytes();
		} catch (IOException ex) {
			throw new UncheckedIOException("기본 사진을 읽지 못했다: classpath:" + DEFAULT_PHOTO, ex);
		}
	}

	/**
	 * 기본 사진(사람 실루엣 PNG)을 돌려준다.
	 * @return 기본 사진 바이트 (호출할 때마다 새 배열이므로 바꿔도 된다)
	 */
	public byte[] defaultPhoto() {
		return defaultPhoto.clone();
	}

	/**
	 * 올린 사진을 검증하고 내용을 읽는다.
	 *   - 크기가 board.user.photo.max-size 를 넘으면 413 PHOTO_SIZE_EXCEEDED
	 *   - 빈 파일, 확장자가 .png / .jpg / .jpeg 가 아닌 파일, 내용이 PNG·JPEG 이미지가 아닌 파일은 400 PHOTO_INVALID_TYPE
	 * @param file 올린 사진 파일
	 * @return 사진 바이트 (BLOB 에 그대로 저장한다)
	 */
	public byte[] read(MultipartFile file) {
		if (file == null || file.isEmpty()) {
			throw new BusinessException(ErrorCode.PHOTO_INVALID_TYPE);
		}
		if (file.getSize() > photoProperties.maxSize().toBytes()) {
			throw new BusinessException(ErrorCode.PHOTO_SIZE_EXCEEDED, photoProperties.maxSizeText());
		}
		String extension = StringUtils.lowerCase(
			StringUtils.substringAfterLast(file.getOriginalFilename(), "."), Locale.ROOT);
		if (!EXTENSIONS.contains(extension)) {
			throw new BusinessException(ErrorCode.PHOTO_INVALID_TYPE);
		}

		byte[] photo;
		try {
			photo = file.getBytes();
		} catch (IOException ex) {
			throw new UncheckedIOException("사진 파일을 읽지 못했다: " + file.getOriginalFilename(), ex);
		}
		if (mediaTypeOf(photo) == null || !isReadableImage(photo)) {
			throw new BusinessException(ErrorCode.PHOTO_INVALID_TYPE);
		}
		return photo;
	}

	/**
	 * 사진 내용의 시그니처로 Content-Type 을 정한다.
	 * @param photo 사진 바이트
	 * @return {@code image/png} 또는 {@code image/jpeg}, 둘 다 아니면 null
	 */
	public static MediaType mediaTypeOf(byte[] photo) {
		if (startsWith(photo, PNG_SIGNATURE)) {
			return MediaType.IMAGE_PNG;
		}
		if (startsWith(photo, JPEG_SIGNATURE)) {
			return MediaType.IMAGE_JPEG;
		}
		return null;
	}

	private static boolean startsWith(byte[] data, byte[] prefix) {
		if (data == null || data.length < prefix.length) {
			return false;
		}
		for (int i = 0; i < prefix.length; i++) {
			if (data[i] != prefix[i]) {
				return false;
			}
		}
		return true;
	}

	/**
	 * ImageIO 로 첫 그림의 가로·세로 크기를 읽어 본다. 시그니처만 맞추고 뒤가 깨진 파일을 걸러 낸다.
	 * 머리 부분만 읽으므로 그림 전체를 메모리에 풀지 않는다.
	 */
	private static boolean isReadableImage(byte[] photo) {
		try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(photo))) {
			Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
			if (!readers.hasNext()) {
				return false;
			}
			ImageReader reader = readers.next();
			try {
				reader.setInput(in, true, true);
				return reader.getWidth(0) > 0 && reader.getHeight(0) > 0;
			} finally {
				reader.dispose();
			}
		} catch (IOException | RuntimeException ex) {
			return false;
		}
	}
}
