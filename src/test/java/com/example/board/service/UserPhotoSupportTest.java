package com.example.board.service;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;

import com.example.base.exception.BusinessException;
import com.example.base.exception.ErrorCode;
import com.example.base.properties.BoardUserPhotoProperties;

/**
 * UserPhotoSupportTest.java
 * @Description
 * <pre>
 *     회원 사진 검증(크기, 확장자, 내용 시그니처, 이미지로 읽히는지)과 기본 사진 단위 테스트
 *       - 시험용 PNG·JPEG 는 ImageIO 로 메모리에서 만든다. (테스트 리소스 파일 불필요)
 * </pre>
 * @Author iwlee
 * @Since 2026.11.28
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.28        iwlee               최초 생성
 * </pre>
 */
class UserPhotoSupportTest {

	private final UserPhotoSupport support = new UserPhotoSupport(
		new BoardUserPhotoProperties(DataSize.ofKilobytes(64)));

	private static byte[] image(String format) throws IOException {
		BufferedImage image = new BufferedImage(30, 40, BufferedImage.TYPE_INT_RGB);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(image, format, out);
		return out.toByteArray();
	}

	private static MockMultipartFile file(String fileName, byte[] content) {
		return new MockMultipartFile("photo", fileName, "application/octet-stream", content);
	}

	@Test
	void 기본_사진은_PNG이고_부를_때마다_새_배열이다() {
		byte[] photo = support.defaultPhoto();

		assertEquals(MediaType.IMAGE_PNG, UserPhotoSupport.mediaTypeOf(photo));
		assertNotSame(photo, support.defaultPhoto());
		assertArrayEquals(photo, support.defaultPhoto());
	}

	@Test
	void PNG와_JPG_사진은_내용_그대로_읽는다() throws IOException {
		byte[] png = image("png");
		byte[] jpeg = image("jpg");

		assertArrayEquals(png, support.read(file("me.PNG", png)));
		assertArrayEquals(jpeg, support.read(file("me.jpg", jpeg)));
		assertArrayEquals(jpeg, support.read(file("me.jpeg", jpeg)));
		assertEquals(MediaType.IMAGE_PNG, UserPhotoSupport.mediaTypeOf(png));
		assertEquals(MediaType.IMAGE_JPEG, UserPhotoSupport.mediaTypeOf(jpeg));
	}

	@Test
	void 확장자가_PNG_JPG가_아니면_올릴_수_없다() throws IOException {
		byte[] png = image("png");

		for (String fileName : new String[] {"me.gif", "me", "me.png.exe"}) {
			BusinessException ex = assertThrows(BusinessException.class, () -> support.read(file(fileName, png)));
			assertEquals(ErrorCode.PHOTO_INVALID_TYPE, ex.getErrorCode(), fileName);
		}
	}

	@Test
	void 확장자만_바꾼_다른_형식의_파일은_올릴_수_없다() throws IOException {
		byte[] gif = image("gif");

		BusinessException ex = assertThrows(BusinessException.class, () -> support.read(file("me.png", gif)));

		assertEquals(ErrorCode.PHOTO_INVALID_TYPE, ex.getErrorCode());
		assertNull(UserPhotoSupport.mediaTypeOf(gif));
	}

	@Test
	void 시그니처만_맞고_깨진_파일은_올릴_수_없다() throws IOException {
		byte[] broken = Arrays.copyOf(image("png"), 12);

		BusinessException ex = assertThrows(BusinessException.class, () -> support.read(file("me.png", broken)));

		assertEquals(ErrorCode.PHOTO_INVALID_TYPE, ex.getErrorCode());
	}

	@Test
	void 빈_파일은_올릴_수_없다() {
		BusinessException ex = assertThrows(BusinessException.class, () -> support.read(file("me.png", new byte[0])));

		assertEquals(ErrorCode.PHOTO_INVALID_TYPE, ex.getErrorCode());
	}

	@Test
	void 최대_크기를_넘는_사진은_올릴_수_없다() {
		byte[] large = new byte[(int)DataSize.ofKilobytes(64).toBytes() + 1];

		BusinessException ex = assertThrows(BusinessException.class, () -> support.read(file("me.png", large)));

		assertEquals(ErrorCode.PHOTO_SIZE_EXCEEDED, ex.getErrorCode());
	}
}
