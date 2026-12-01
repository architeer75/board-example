package com.example.base.config;

import java.io.IOException;

import org.apache.ibatis.logging.nologging.NoLoggingImpl;
import org.apache.ibatis.type.JdbcType;
import org.mybatis.spring.boot.autoconfigure.ConfigurationCustomizer;
import org.mybatis.spring.boot.autoconfigure.SqlSessionFactoryBeanCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import com.example.base.properties.BoardDatabaseProperties;

/**
 * MyBatisConfig.java
 * @Description
 * <pre>
 *     MyBatis Config
 *       - SqlSessionFactory 는 mybatis-spring-boot-starter 자동 구성이 만든다. 여기서는 Customizer 빈으로 설정값만 넣는다.
 *         (DataSource·트랜잭션 연결, Interceptor 빈 자동 등록(CommonColumnInterceptor)은 자동 구성이 그대로 한다)
 *         SqlSessionFactory 를 직접 빈으로 만들면 자동 구성이 빠지므로 그 일을 모두 직접 해야 한다. 그래서 쓰지 않는다.
 *       - 설정을 application.yml(mybatis.*) 대신 Java 로 둔 이유
 *         1. 클래스·상수를 컴파일러가 검사한다. (NoLoggingImpl.class, JdbcType.NULL. yml 문자열은 기동해야 오타가 드러난다)
 *         2. 매퍼 XML 위치를 검증된 사용 DB(BoardDatabaseProperties)로 정하고, XML 이 하나도 없으면 기동을 멈춘다.
 *            (yml 이면 0개여도 기동되고 첫 쿼리에서 Invalid bound statement 가 난다)
 *         3. 프로파일(local/dev/prod)마다 바뀌는 값이 아니라 프로젝트 규칙이므로 실행 인자로 바꿀 필요가 없다.
 *       - application.yml 에 mybatis.* 를 다시 넣지 않는다. 두 곳에서 설정하면 어느 값이 적용됐는지 알기 어렵다.
 *         (Customizer 는 yml 값을 읽은 뒤에 실행되므로 같은 항목이면 이 클래스의 값이 이긴다)
 * </pre>
 * @Author iwlee
 * @Since 2026.12.01
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.12.01        iwlee               최초 생성 (application.yml 의 mybatis.* 를 옮김)
 * </pre>
 */
@Configuration
public class MyBatisConfig {

	/** resultType·parameterType 에 VO 를 짧은 이름(BoardPostVo)으로 쓰게 하는 패키지 (쉼표로 구분) */
	static final String TYPE_ALIASES_PACKAGE = "com.example.board.domain,com.example.base.domain";

	/** 매퍼 XML 위치 형식 (%s = 사용 DB, mysql 또는 postgresql). 매퍼 인터페이스(Java)는 DB 와 관계없이 하나다. */
	static final String MAPPER_LOCATION_FORMAT = "classpath:sqlmap/%s/**/*.xml";

	/**
	 * MyBatis {@code Configuration} 설정을 넣는다.
	 *   - mapUnderscoreToCamelCase : 컬럼 POST_ID → VO 필드 postId 자동 매핑
	 *   - jdbcTypeForNull : null 파라미터를 JDBC NULL 타입으로 보낸다. (드라이버가 타입을 몰라 실패하는 경우 방지)
	 *   - logImpl : SQL 로그는 P6Spy(spy.properties)가 파라미터를 바인딩한 형태로 남기므로
	 *               MyBatis 자체 로그(Preparing/Parameters)는 끈다.
	 * @return MyBatis Configuration Customizer
	 */
	@Bean
	public ConfigurationCustomizer myBatisConfigurationCustomizer() {
		return configuration -> {
			configuration.setMapUnderscoreToCamelCase(true);
			configuration.setJdbcTypeForNull(JdbcType.NULL);
			configuration.setLogImpl(NoLoggingImpl.class);
		};
	}

	/**
	 * 매퍼 XML 위치와 타입 별칭 패키지를 넣는다.
	 * 사용 DB(-Dusedb, board.database.type)의 매퍼 XML 폴더만 읽고, 하나도 없으면 기동을 멈춘다.
	 * @param databaseProperties 사용 DB 설정 (mysql / postgresql 로 검증된 값)
	 * @return SqlSessionFactoryBean Customizer
	 */
	@Bean
	public SqlSessionFactoryBeanCustomizer myBatisSqlSessionFactoryBeanCustomizer(
		BoardDatabaseProperties databaseProperties) {
		Resource[] mappers = findMappers(mapperLocation(databaseProperties.type()));
		return factoryBean -> {
			factoryBean.setMapperLocations(mappers);
			factoryBean.setTypeAliasesPackage(TYPE_ALIASES_PACKAGE);
		};
	}

	/**
	 * 사용 DB 의 매퍼 XML 위치 패턴을 만든다.
	 * @param databaseType 사용 DB (mysql / postgresql)
	 * @return 매퍼 XML 위치 패턴 (예: classpath:sqlmap/mysql/**{@literal /}*.xml)
	 */
	static String mapperLocation(String databaseType) {
		return String.format(MAPPER_LOCATION_FORMAT, databaseType);
	}

	/**
	 * 위치 패턴에 맞는 매퍼 XML 을 찾는다. 하나도 없으면 기동을 멈춘다.
	 * @param location 위치 패턴
	 * @return 매퍼 XML 목록
	 */
	static Resource[] findMappers(String location) {
		try {
			Resource[] mappers = new PathMatchingResourcePatternResolver().getResources(location);
			if (mappers.length == 0) {
				throw new IllegalStateException("매퍼 XML 이 없습니다: " + location);
			}
			return mappers;
		} catch (IOException e) {
			throw new IllegalStateException("매퍼 XML 을 읽지 못했습니다: " + location, e);
		}
	}
}
