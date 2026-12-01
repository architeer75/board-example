# 개발 가이드

API 테스트, 빌드, 주석 작성 규칙, 코딩 컨벤션을 설명한다.

## API 테스트 (IntelliJ IDEA HTTP Client)
- `docs/test-api/` 의 `test-api-board.http` 게시판(게시글·댓글·첨부·권한·삭제 제약·관리자 엑셀/여러 건 삭제), `test-api-user.http` 회원 가입·회원 정보, `test-api-zipcode.http` 도로명주소 검색,
  `test-api-admin.http` 어드민(관리자 로그인·사용자 관리·로그인 실패 잠금/해제), `test-api-auth.http` 자동 로그인(로그인 상태 유지)
- 각 파일을 위에서부터 순서대로 실행한다. 요청 제목의 `(코드 오류코드)` 가 기대 응답이다. (예: `(403 NOT_OWNER)`)
- 실행할 때마다 게시글(엑셀 업로드 10건 포함)과 회원이 등록된다. 시험 회원 정리 SQL 은 `test-api-user.http` 머리말 참고

## 빌드 (백엔드 + 프론트엔드 한 번에)
    gradle build              # build/libs/board-0.0.1-SNAPSHOT.jar (React 포함)
    gradle build -PskipFrontend   # 백엔드만
    java -jar build/libs/board-0.0.1-SNAPSHOT.jar   # http://localhost:8080 에서 화면까지 제공

Node.js 는 `ZIPDEV\bin\node*` 폴더를 자동으로 사용한다. 다른 위치는 `-PnodeHome=경로` 로 지정한다.

Maven 으로도 같은 결과물을 만들 수 있다 (`pom.xml`, Maven Wrapper `mvnw` 포함). `build.gradle` 을 바꾸면 `pom.xml` 도 같이 맞춘다.

    mvnw package                  # target/board-0.0.1-SNAPSHOT.jar (React 포함, 테스트 + Checkstyle + Spotless 검사)
    mvnw package -DskipFrontend   # 백엔드만
    mvnw package -DnodeHome=D:/ZIPDEV/bin/node-v26.13.0-win-x64   # Node.js 위치 지정 (미지정 시 PATH 의 npm 사용)
    java -jar target/board-0.0.1-SNAPSHOT.jar

## 코드 커버리지 (JaCoCo)
단위 테스트의 라인 커버리지가 80% 이상이어야 한다. 80% 미만이면 `gradle build`(`check`)·`mvnw package` 가 실패한다.

    gradle test -PskipFrontend                              # 테스트 + 리포트 (build/reports/jacoco/test/html/index.html)
    gradle jacocoTestCoverageVerification -PskipFrontend    # 80% 검사만
    mvnw test -DskipFrontend                                # 테스트 + 리포트 + 80% 검사 (target/site/jacoco/index.html)

- 새 클래스를 추가하면 단위 테스트도 함께 추가한다. 컨트롤러는 `MockMvcBuilders.standaloneSetup` 에 `ExceptionAdvice` 를 붙여
  서비스를 mock 으로 바꿔 검사한다. (`AuthControllerTest`, `UserControllerTest`)
  `@AuthenticationPrincipal` 은 `AuthenticationPrincipalArgumentResolver` 를 등록하고 `SecurityContextHolder` 에 사용자를 넣는다.
- 필터·인터셉터·쿠키처럼 서블릿 API 만 쓰는 클래스는 `MockHttpServletRequest`/`MockHttpServletResponse` 로 직접 호출한다.

## 주석 작성 규칙 (Javadoc)
주석은 한국어 평서문(`~한다`)으로 쓰고, 무엇을 하는지와 함께 그렇게 한 이유·제약을 적는다. 모든 Javadoc 은 `javadoc` 으로 문서를 만들 때 오류·경고가 없어야 한다.

- 메서드·생성자 Javadoc : public·protected 메서드와 생성자에는 반드시 단다. (private 은 필요할 때)
  - 첫 줄은 무엇을 하는지 한 문장으로 쓰고 마침표로 끝낸다. 필요하면 다음 줄부터 설명을 덧붙인다.
  - 파라미터마다 `@param`(제네릭 메서드는 `@param <T>` 도), 반환값이 있으면 `@return`, 던지는 checked 예외는 `@throws` 를 쓴다.
  - 태그 순서는 `@param` → `@return` → `@throws` → `@see` → `@since` → `@deprecated` 이고, 태그에는 설명을 꼭 쓴다.
  - `@Override` 메서드는 상위 타입의 Javadoc 을 물려받으므로 생략할 수 있다. 단순 getter/setter(`return x;`, `this.x = x;`)도 생략할 수 있다.
  - public·protected 메서드는 한 줄로 끝나도 `/**` 와 `*/` 를 따로 쓰는 여러 줄 형식을 쓴다. private 메서드·필드·상수는 한 줄 `/** ... */` 도 된다.

      /**
       * 두 정수 중 더 큰 값을 반환한다.
       * @param a 비교할 첫 번째 정수
       * @param b 비교할 두 번째 정수
       * @return {@code a}와 {@code b} 중 큰 값
       */
      public int max(int a, int b) {
          /* 복잡한 조건문이나 여러 줄 설명이 필요할 때 블록 주석을 쓴다. */
          return a >= b ? a : b;
      }

- 메서드 안 주석 : 한 줄이면 `//`, 두 줄 이상이면 `/* */` 블록 주석을 쓴다. 메서드 안에서 `/** */`(Javadoc)는 쓰지 않는다.
- Javadoc 본문에서 주의할 것 (doclint 오류)
  - `<`, `>`, `&` 는 `{@code ...}` 안에 쓰거나 `&lt;` `&gt;` `&amp;` 로 쓴다. (예: `{@code List<String>}`, 화살표는 `->` 대신 `→`)
  - 줄 첫머리의 `@이름` 은 블록 태그로 해석되므로 어노테이션 이름은 `{@code @Transactional}` 처럼 쓴다.
  - `{@link}` 는 실제로 있는 클래스·멤버만 가리킨다. 확실하지 않으면 `{@code}` 를 쓴다.
  - HTML 은 닫는 태그까지 쓰고(`<pre>...</pre>`), 스스로 닫는 태그(`<br/>`)는 쓰지 않는다.
- 클래스 헤더 주석(`@Description` · `@Author` · `@Since` · `@Modification`)은 그대로 쓴다. javadoc 사용자 정의 태그로 등록되어 있다.
- 강제 방법
  - Checkstyle (`rule-config/naver-checkstyle-rules.xml` 의 `board : Javadoc 표준` 묶음) : Javadoc 누락, `@param`/`@return` 누락·불일치,
    빈 태그 설명, 태그 순서·위치, 잘못된 위치의 Javadoc, 빈 Javadoc 을 검사한다.
  - javadoc doclint : `gradle javadoc`(→ `build/docs/javadoc`), `mvnw package`(→ `target/reports/apidocs`) 가 주석의 HTML·참조·태그 오류(이스케이프 안 된 `<` 등)를 검사하고
    경고가 1건이라도 있으면 실패한다. (`-Xdoclint:all,-missing -Werror`, 누락 검사는 Checkstyle 이 맡는다)
  - 둘 다 `gradle build`(check 단계), `mvnw package` 에 포함된다.

## 코딩 컨벤션 (네이버 Java 코딩 컨벤션)
[네이버 캠퍼스 핵데이 Java 코딩 컨벤션](https://github.com/naver/hackday-conventions-java) 을 따른다.
주요 규칙은 탭 들여쓰기(4칸), 한 줄 최대 120자, LF 줄바꿈, 파일 끝 개행, `*` import 금지, import 그룹 순서(static → java → javax → org → net → com → 기타 → com.nhncorp → com.navercorp → com.naver)다.

- 프로젝트 추가 규칙 : 타입이 `XxxVo` 인 파라미터(메서드·생성자·람다·레코드 컴포넌트)와 지역 변수(향상된 for, instanceof 패턴 포함)는
  타입 이름의 첫 글자만 소문자로 바꾼 `xxxVo` 로 쓴다. (예: `LoginRequestVo loginRequestVo`, `BoardSearchVo boardSearchVo`, `UserSessionVo userSessionVo = ...`)
  같은 범위에 같은 타입 변수가 여럿이면 역할을 앞에 붙여 구분한다. (예: `BoardPostVo boardPostVo` 와 `BoardPostVo parentBoardPostVo`)
  `HttpServletRequest request`, `MultipartFile file` 처럼 누구나 아는 공통 클래스는 대상이 아니다.
  매퍼 XML 은 단일 파라미터의 속성 이름(`#{keyword}`)으로 값을 읽으므로 파라미터 이름을 바꿔도 SQL 은 그대로다.
  Checkstyle `[vo-variable-name]` 이 검사한다.
- Lombok 사용 규칙 (`lombok.config` 가 금지 기능을 컴파일 오류로 막는다)
  - `@Data`, `@Value`, `@AllArgsConstructor`, `@SneakyThrows`, `lombok.experimental.*` 는 쓰지 않는다.
    필요한 것만 `@Getter`, `@Setter`, `@ToString`, `@NoArgsConstructor`, `@RequiredArgsConstructor`(생성자 주입)로 붙이고,
    인자가 많은 생성자는 명시적으로 작성해 `@Builder` 를 붙인다. 불변 값 객체는 record 를 쓴다.
  - 서버가 채우는 필드(조회자, 권한, 내부 판단값)는 setter 를 만들지 않는다. (`@Setter(AccessLevel.NONE)` + 의미 있는 이름의 메서드)
    쿼리 문자열·multipart 폼은 setter 로 바인딩되므로 `@JsonIgnore` 만으로는 막히지 않는다. (`BoardSearchVo.applyViewer`)
    multipart 로 받는 VO 는 `@InitBinder` 의 `setAllowedFields` 로 입력 항목만 바인딩한다. (`BoardController`, `UserController`)
  - 인증 주체(`UserSessionVo`)는 클래스 전체에 `@Setter` 를 두지 않는다. (로그인 중 바뀌는 email 만 허용)
- 비밀번호·토큰 해시·파일 내용처럼 로그에 남기면 안 되는 필드는 필드 위에 `@ToString.Exclude` 를 붙인다.
  클래스의 `@ToString(exclude = "...")` 는 쓰지 않는다. 필드 이름을 문자열로 적어서 이름을 바꿔도 컴파일 오류가 나지 않고
  (Lombok 경고만 난다), 필드를 볼 때 로그에서 빠진다는 사실이 보이지 않는다.
- 공통 유틸리티 (`com.example.base.utils`)
  - 업무와 무관하고 여러 곳에서 다시 쓸 코드는 클래스 안의 `private static` 메서드로 두지 않고 유틸리티 클래스로 옮긴다.
    업무 규칙(비밀글 열람 판단 등)은 서비스에, 한 클래스에서만 쓰는 형식 처리(SQL 로그 정렬 등)는 그 클래스에 둔다.
  - 유틸리티 클래스는 `final` 과 private 생성자로 인스턴스와 상속을 막는다. (`@UtilityClass` 는 experimental 이라 쓰지 않는다)
  - 라이브러리에 같은 기능이 있으면 먼저 쓴다. (예: 근원 예외는 commons-lang3 `ExceptionUtils.getRootCause`)
    이름도 라이브러리 클래스(`StringUtils`, `ExceptionUtils` 등)와 겹치지 않게 짓는다. (import 를 잘못 고르는 실수 방지)
  - 현재 유틸리티

    | 클래스 | 기능 |
    |---|---|
    | `SessionUtils` | 로그인 사용자 조회, 세션 시작(`startSession`)·종료(`endSession`), 비밀글 열람 상태 |
    | `CryptoUtils` | 무작위 토큰(`randomToken`), SHA-256(`sha256Hex`), 고정 시간 비교(`constantTimeEquals`) |
    | `HttpUtils` | 다운로드 `Content-Disposition`(`attachment`), 상태 코드 문구(`statusText`) |
    | `FileNameUtils` | 업로드 원본 이름 정리(`safeName`), 안전한 확장자(`extension`) |
    | `ExcelUtils` | 엑셀 다운로드·업로드·양식 (`@ExcelColumn`) |

- 매퍼 XML 의 비교 연산자 (`sqlmap/{mysql,postgresql}/**/*.xml`)
  - SQL 에 `&lt;` `&gt;` 같은 XML 이스케이프를 쓰지 않는다. 읽기 어렵고, SQL 도구에 그대로 붙여 실행할 수 없다.
  - 같지 않음은 `<>` 대신 `!=` 를 쓴다. (MySQL·PostgreSQL 모두 지원, 이스케이프가 필요 없다)
  - `<`, `<=` 가 들어가는 SQL 은 `<![CDATA[ ... ]]>` 로 감싼다. `>`, `>=` 는 XML 에서 그대로 써도 된다.
  - CDATA 안의 `<if>`·`<where>`·`<foreach>` 는 태그가 아닌 글자로 처리되어 동작하지 않는다.
    동적 SQL 태그가 있는 문장은 전체가 아니라 비교식만 감싼다. (예: `AND REG_DT <![CDATA[<]]> #{toDate}`)
    `#{}`·`${}` 는 CDATA 안에서도 바인딩된다.

        <delete id="deleteExpiredLoginTokens">
            <![CDATA[
            DELETE FROM TB_BOARD_LOGIN_TOKEN
             WHERE USER_ID = #{userId}
               AND EXPIRES_AT < #{now}
            ]]>
        </delete>

- 규칙 파일: `rule-config/`
  - `naver-checkstyle-rules.xml`, `naver-checkstyle-suppressions.xml` : Checkstyle 규칙 (테스트 소스는 한글 메서드명 허용)
  - `naver-eclipse-formatter.xml` : Spotless 자동 포맷팅용 (IntelliJ 포맷터 결과와 맞추려고 4개 항목 조정, `board:` 주석 참고)
  - `naver-intellij-formatter.xml` : IntelliJ 코드 스타일 원본
- Gradle

      gradle spotlessApply -PskipFrontend    # 소스를 컨벤션에 맞게 자동 포맷팅
      gradle spotlessCheck checkstyleMain checkstyleTest -PskipFrontend   # 위반 검사 (build/reports/checkstyle)
      gradle javadoc -PskipFrontend          # Javadoc 생성 + doclint 검사 (build/docs/javadoc)

  `gradle build`(`check`) 에 포함되므로 위반이 있으면 빌드가 실패한다. 꼭 필요한 곳은 `// @checkstyle:off` ~ `// @checkstyle:on` 으로 제외한다.
- Maven

      mvnw spotless:apply                    # 소스를 컨벤션에 맞게 자동 포맷팅
      mvnw spotless:check checkstyle:check   # 위반 검사 (target/checkstyle-result.xml)

  `mvnw package` 등 모든 빌드의 validate 단계에서 먼저 검사하므로 위반이 있으면 빌드가 실패한다.
- IntelliJ IDEA
  - 코드 스타일: `.idea/codeStyles/Project.xml` (프로젝트 설정, 자동 적용) + `.editorconfig`
  - Checkstyle: [CheckStyle-IDEA](https://plugins.jetbrains.com/plugin/1065-checkstyle-idea) 플러그인을 설치하면 `.idea/checkstyle-idea.xml` 의 네이버 규칙이 자동 활성화된다.
  - 권장: Settings > Tools > Actions on Save 에서 `Reformat code`, `Optimize imports` 체크
