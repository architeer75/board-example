package com.example.base.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import org.apache.ibatis.logging.nologging.NoLoggingImpl;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.type.JdbcType;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;

/**
 * MyBatisConfigTest.java
 * @Description
 * <pre>
 *     MyBatis 설정 테스트 (Spring 컨텍스트 없이 Customizer 와 매퍼 XML 탐색만 확인한다)
 *       - 사용 DB 마다 같은 이름의 매퍼 XML 이 모두 있는지 (한쪽 DB 에만 매퍼를 추가하는 실수 방지)
 *       - 매퍼 XML 이 없는 위치면 기동을 멈추는지
 *       - Configuration 설정값
 * </pre>
 * @Author iwlee
 * @Since 2026.12.01
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.12.01        iwlee               최초 생성
 * </pre>
 */
class MyBatisConfigTest {

	@Test
	void 두_DB의_매퍼_XML_이름이_같다() {
		Set<String> mysql = fileNames(MyBatisConfig.findMappers(MyBatisConfig.mapperLocation("mysql")));
		Set<String> postgresql = fileNames(MyBatisConfig.findMappers(MyBatisConfig.mapperLocation("postgresql")));

		assertTrue(mysql.contains("BoardMapper.xml"), mysql.toString());
		assertEquals(mysql, postgresql);
	}

	@Test
	void 매퍼_XML이_없으면_기동을_멈춘다() {
		IllegalStateException exception = assertThrows(IllegalStateException.class,
			() -> MyBatisConfig.findMappers(MyBatisConfig.mapperLocation("oracle")));

		assertTrue(exception.getMessage().contains("classpath:sqlmap/oracle/"), exception.getMessage());
	}

	@Test
	void Configuration_설정값을_넣는다() {
		Configuration configuration = new Configuration();

		new MyBatisConfig().myBatisConfigurationCustomizer().customize(configuration);

		assertTrue(configuration.isMapUnderscoreToCamelCase());
		assertEquals(JdbcType.NULL, configuration.getJdbcTypeForNull());
		assertEquals(NoLoggingImpl.class, configuration.getLogImpl());
	}

	private static Set<String> fileNames(Resource[] resources) {
		return Arrays.stream(resources).map(Resource::getFilename).collect(Collectors.toSet());
	}
}
