package com.example.base.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Pattern;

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
 *       - key 규칙 : 영문 소문자와 점(.)으로만, 세 단어 이하 (Bean Validation 표준 key 만 예외)
 *       - ErrorCode 마다 key 가 다른지 (같은 key 를 두 오류가 나눠 쓰면 문구를 따로 고칠 수 없다)
 * </pre>
 * @Author iwlee
 * @Since 2026.11.28
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.28        iwlee               최초 생성
 * 2026.12.01        iwlee               key 규칙(소문자·점·세 단어 이하)과 ErrorCode key 중복 검사 추가
 * </pre>
 */
class MessageSourceConfigTest {

	/** key 규칙 : 영문 소문자 단어를 점으로 이어 최대 세 단어 (예: error.invalid.input) */
	private static final Pattern KEY_RULE = Pattern.compile("[a-z]+(\\.[a-z]+){0,2}");

	/** Bean Validation 표준 key (jakarta.validation.constraints.NotBlank.message 등). 이름을 정할 수 없으므로 규칙에서 뺀다 */
	private static final Pattern BEAN_VALIDATION_KEY = Pattern
		.compile("jakarta\\.validation\\.constraints\\.[A-Za-z]+\\.message");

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

	@Test
	void 모든_key는_소문자와_점으로_세_단어_이하다() throws IOException {
		for (String file : files()) {
			for (String key : load(file).stringPropertyNames()) {
				assertTrue(KEY_RULE.matcher(key).matches() || BEAN_VALIDATION_KEY.matcher(key).matches(),
					file + " : " + key);
			}
		}
	}

	@Test
	void ErrorCode마다_key가_다르고_규칙을_지킨다() {
		Set<String> keys = new HashSet<>();
		for (ErrorCode code : ErrorCode.values()) {
			assertTrue(KEY_RULE.matcher(code.getMessageKey()).matches(), code.name());
			assertTrue(keys.add(code.getMessageKey()), code.name() + " key 중복 : " + code.getMessageKey());
		}
	}

	private static List<String> files() {
		List<String> files = new ArrayList<>(List.of("message/messages.properties"));
		LANGUAGES.forEach(lang -> files.add("message/messages_" + lang + ".properties"));
		return files;
	}

	private static Properties load(String path) throws IOException {
		return PropertiesLoaderUtils.loadProperties(new ClassPathResource(path));
	}
}
