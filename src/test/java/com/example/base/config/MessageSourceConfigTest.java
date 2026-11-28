package com.example.base.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.context.MessageSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;

import com.example.base.exception.ErrorCode;

/**
 * MessageSourceConfigTest.java
 * @Description
 * <pre>
 *     메시지소스 다국어 파일 검증
 *       - 모든 언어 파일의 key 가 기본 파일(한국어)과 같은지
 *       - 모든 ErrorCode 의 메시지가 모든 언어에 있는지
 *       - 지원하지 않는 언어는 한국어로 응답하는지
 * </pre>
 * @Author iwlee
 * @Since 2026.11.08
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.08        iwlee               최초 생성
 * </pre>
 */
class MessageSourceConfigTest {

	private static final List<String> LANGUAGES = List.of("en", "de", "fr", "zh", "ja");

	private final MessageSource messageSource = new MessageSourceConfig().messageSource();

	@Test
	void 모든_언어_파일의_key가_기본_파일과_같다() throws IOException {
		Set<String> baseKeys = load("message/messages.properties").stringPropertyNames();

		for (String lang : LANGUAGES) {
			assertEquals(baseKeys, load("message/messages_" + lang + ".properties").stringPropertyNames(), lang);
		}
	}

	@Test
	void 모든_ErrorCode_메시지가_모든_언어에_있다() {
		for (ErrorCode code : ErrorCode.values()) {
			String ko = messageSource.getMessage(code.getMessageKey(), null, Locale.KOREAN);
			assertNotEquals(code.getMessageKey(), ko, code + " (ko)");

			for (String lang : LANGUAGES) {
				String message = messageSource.getMessage(code.getMessageKey(), null, Locale.forLanguageTag(lang));
				assertNotEquals(ko, message, code + " (" + lang + ") 번역 누락");
			}
		}
	}

	@Test
	void 메시지_인자를_언어별로_치환한다() {
		Object[] args = {"10MB"};
		String key = ErrorCode.FILE_SIZE_EXCEEDED.getMessageKey();

		assertEquals("첨부 파일은 파일당 최대 10MB까지 업로드할 수 있습니다.", messageSource.getMessage(key, args, Locale.KOREAN));
		assertEquals("Each attachment can be up to 10MB.", messageSource.getMessage(key, args, Locale.US));
		assertEquals("Chaque pièce jointe ne doit pas dépasser 10MB.",
			messageSource.getMessage(key, args, Locale.FRANCE));
		assertEquals("每个附件最大只能上传10MB。", messageSource.getMessage(key, args, Locale.SIMPLIFIED_CHINESE));
	}

	@Test
	void 지원하지_않는_언어는_한국어로_응답한다() {
		String key = ErrorCode.POST_NOT_FOUND.getMessageKey();

		assertEquals("게시글을 찾을 수 없습니다.", messageSource.getMessage(key, null, Locale.forLanguageTag("es")));
	}

	@Test
	void 번역_문구에는_작은따옴표를_쓰지_않는다() throws IOException {
		for (String lang : LANGUAGES) {
			Properties props = load("message/messages_" + lang + ".properties");
			for (String key : props.stringPropertyNames()) {
				assertFalse(props.getProperty(key).contains("'"), lang + " " + key);
			}
		}
	}

	private static Properties load(String path) throws IOException {
		return PropertiesLoaderUtils.loadProperties(new ClassPathResource(path));
	}
}
