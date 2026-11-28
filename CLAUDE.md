# CLAUDE.md

이 파일은 Claude 가 `board` 저장소에서 작업할 때 따르는 규칙과 프로젝트 요약이다.
기능별 상세 명세(API, 오류 코드, 화면 동작)는 `README.md` 가 기준이다. 작업 전에 관련 절을 먼저 읽는다.
이 파일과 코드가 다르면 코드가 맞다. 발견하면 이 파일도 함께 고친다.

## 프로젝트 개요
- 게시판 샘플 프로젝트: 게시글 CRUD, 답글(답변 게시글, 1단계, 붙박이글에는 불가), 비밀글(숫자 네 자리 비밀번호), 최대 6단계 댓글, 첨부 파일(게시글 등록 시에만), 붙박이글(최대 5개, 관리자만), 목록 정렬·검색,
  게시글 논리 삭제, 로그인 세션(연속 실패 시 계정 잠금, 자동 로그인), 회원 가입·회원 정보·회원 사진(MEDIUMBLOB), 도로명주소 검색, 다국어 메시지(ko, en, de, fr, zh, ja), 요청 추적 ID(Trace ID)
- 어드민(`#/admin`, 관리자 전용 백오피스): 관리자 로그인, 왼쪽 메뉴(LNB) + 내용 영역
  - 게시글 관리: 일반 목록 + 관리자 기능(엑셀 다운로드, 엑셀 업로드 일괄 등록, 여러 건 삭제, 다른 사람 글·댓글 수정·삭제)
  - 사용자 관리: TB_BOARD_USER 목록·검색, 권한·상태 변경, 잠금 해제 (삭제는 없다. 로그인을 막을 때는 탈퇴 상태로 바꾼다)
- 백엔드: Spring Boot 3.5.15 / Java 21 / MyBatis(XML 매퍼, starter 3.0.5) / MySQL 9.x 또는 PostgreSQL 18.x / Spring Security(세션) / Jasypt /
  springdoc 2.8 / P6Spy / FastExcel(+ fastexcel-reader, Apache POI 미사용) / commons-lang3 / Lombok / Actuator(health, info)
- 프론트엔드: React 19 + TypeScript 7 + Vite 8 + axios + react-router-dom 7(HashRouter), `frontend/`
- 포트: 백엔드 8080 (Swagger `/api/swagger`, api-docs `/api/api-docs`), 프론트엔드 개발 서버 9090 (`strictPort`)
  - 개발 서버는 `.env.development` 의 `VITE_API_BASE_URL=http://localhost:8080` 으로 백엔드를 직접 호출한다. (CORS, 세션 쿠키 `allowCredentials`)
  - 운영 빌드는 `frontend/dist` 를 jar 의 `static` 에 넣어 같은 origin 으로 제공한다. (`.env.production` 의 값은 빈 문자열)
- 빌드 도구는 Gradle(`build.gradle`)과 Maven(`pom.xml`, `mvnw`) 두 가지를 같은 구성으로 유지한다.
- 이중 DB (README "MySQL / PostgreSQL 이중 DB") : `-Dusedb=postgresql`(또는 환경변수 `USEDB`)로 PostgreSQL, 없으면 MySQL.
  - `board.database.type: ${usedb:mysql}`(`BoardDatabaseProperties`, `mysql|postgresql` 검증)이 매퍼 XML 폴더(`sqlmap/{type}`)와
    접속 정보(`board.datasource.{type}.*`, prod 는 `BOARD_DB_*`)를 고른다. 매퍼 인터페이스는 하나다.
- 목적: 개발자에게 개발 표준과 예제 코드를 보여 주는 샘플 프로젝트다. 코드·주석·문서가 곧 예제이므로 이유까지 적는다.
- 프로파일 (README "프로파일별 운영 구성")
  - local : `D:\ZIPDEV` 압축 개발 환경(IntelliJ, MySQL 바이너리·테스트 데이터 포함). `http://localhost:9090`(Vite) → API `localhost:8080`
  - dev   : 외부 MySQL + 개발 서버에서 `java -jar`. `http://{서버 IP}:8080` (HTTP, jar 가 화면까지 제공)
  - prod  : Nginx(HTTPS, 도메인) → jar 8080. `server.forward-headers-strategy: native`, 세션 쿠키 `secure: true`
  - Vite 개발 서버(9090)는 local 에서만 쓴다. HTTP 로 접속하는 local·dev 에서는 Secure 쿠키가 저장되지 않으므로,
    쿠키에 Secure 를 고정하지 말고 프로파일 설정이나 `request.isSecure()` 로 정한다.

## 작업 방식 (Git)
- 작업 브랜치는 `develop` (원격 기본 브랜치도 `develop`). 수정 후 `develop` 에 commit·push 하고,
  사용자가 DB 접속이 되는 환경에서 IntelliJ 로 pull 받아 검토·테스트한다.
- `main` 에는 직접 push 하지 않는다.
- 커밋 작성자: `Architeer <leeilwoong@gmail.com>`
  - 이 작업 환경의 기본 git 설정은 다른 값이므로 커밋 전에 `git config user.name "Architeer"` / `git config user.email "leeilwoong@gmail.com"` 을 먼저 지정한다.
- 커밋 메시지는 한국어로, 바뀐 내용을 쉼표로 이어 요약한다. (예: `게시판 반응형 화면, 목록 열 너비 조절, 페이지 이동 개선`)
- 클론은 얕은 클론(shallow)이므로 push 는 `git -c push.negotiate=true push origin develop` 로 한다.
- push 할 때 이 작업 환경에서 실행·검증하지 못한 부분(SQL, DB 연동, 백엔드 빌드·테스트·컨벤션 검사 등)을 사용자에게 따로 알린다.

## 폴더 구조
```
src/main/java/com/example/
  BoardApplication.java
  base/                    공통 기반 (업무와 무관한 재사용 코드)
    annotation/            @ExcelColumn (엑셀 열 정의: header, order, width, comment)
    aop/                   ExceptionAdvice (전역 예외 → ApiErrorResponse)
    config/                *Config 클래스만 둔다: Security(인증·CORS), Web(Locale·인터셉터·/admin 리다이렉트), MessageSource, Jasypt, Swagger
    controller/            AuthController (/api/auth/v1)
    domain/                ApiResponse, ApiErrorResponse, BaseVo, PagingVo, LoginVo, LoginUserVo, UserSessionVo
    exception/             BusinessException, ErrorCode, ExcelValidationException
    filter/                TraceIdFilter (MDC traceId, X-Correlation-Id)
    interceptor/           HttpInterceptor (API 요청/응답 로그, X-Screen-Id), AdminInterceptor (/api/admin/** 관리자 검사, 자동 로그인 재인증)
    listener/              ApplicationLifecycleLogger (기동·종료 로그)
    mapper/, service/      인증 (AuthMapper, AuthService/impl : 로그인, 관리자 로그인, 연속 실패 잠금)
                           자동 로그인 (LoginTokenMapper, LoginTokenService/impl : 토큰 발급·검증·교체·복제 감지·비밀번호 변경 시 전체 폐기)
    mybatis/               CommonColumnInterceptor (CREATED_BY/UPDATED_BY 자동 채움), MyBatisBatchExecutor
    p6spy/                 P6SpySqlFormatter (SQL 로그 형식)
    properties/            application.yml 의 board.* 설정 (@ConfigurationProperties record, 설정 그룹마다 하나)
                           BoardAuthProperties(로그인 실패 잠금·자동 로그인), BoardFileProperties(첨부 파일),
                           BoardExcelProperties(엑셀 다운로드·업로드), BoardUserPhotoProperties(회원 사진 최대 크기),
                           BoardDatabaseProperties(사용 DB: mysql / postgresql)
    progress/              NdjsonProgressStream, ProgressListener (엑셀 업로드 진행 상황 스트리밍)
    security/              SessionAuthenticationEntryPoint, UserSessionSecurityContextRepository,
                           RememberMeFilter (세션 없을 때 자동 로그인), RememberMeCookies (BOARD_REMEMBER_ME, HTTPS 일 때만 Secure)
    utils/                 SessionUtils (로그인 사용자, startSession, 비밀글 열람 상태), ExcelUtils (write / read / template)
  board/                   업무 (게시판·회원·우편번호·어드민)
    controller/            BoardController, UserController, ZipcodeController, AdminController (어드민 사용자 관리 /api/admin/v1)
    domain/  mapper/  service/  service/impl/   (BoardFileStorage: 첨부 파일 저장, UserPhotoSupport: 회원 사진 기본값·검증,
                                                 Admin* : 어드민 사용자 관리)
src/main/resources/
  application.yml          공통 + local / dev / prod 프로파일 (기본 local)
  sqlmap/{mysql,postgresql}/{base,board}/*Mapper.xml   DB 별 SQL (같은 namespace·id, type-aliases-package 에 com.example.{board,base}.domain)
  message/messages*.properties   ko(기본), en, de, fr, zh, ja
  image/default-photo.png  회원 기본 사진 (frontend/src/assets/images 와 같은 파일, frontend/tools/make_default_photo.py)
  logback-spring.xml, spy.properties, banner.txt
src/test/java/...          JUnit 5 + Mockito 단위 테스트 (DB·Spring 컨텍스트 불필요)
src/test/resources/excel/upload/   엑셀 업로드 테스트 파일 01~11 (예상 결과는 그 폴더의 README.md)
frontend/src/
  api/        client.ts(axios 공통), loading.ts(요청 중 로딩 상태), boardApi / authApi / userApi / zipcodeApi / adminApi
  auth/       AuthContext, RequireAuth, RequireAdmin, loginDefaults
  pages/      LoginPage, SignupPage, PostListPage, PostDetailPage, PostFormPage, SecretPostPage(비밀글 비밀번호 입력), UserDetailPage, MyInfoPage(개인정보 수정)
    admin/    AdminLoginPage, AdminPostListPage, AdminUserListPage, AdminUserDetailPage
  components/ Pagination, ListToolbar(총 N건 + 버튼 줄), EmailLink(mailto), SortIcon(정렬 방향), ColumnResizer, Comment*, ExcelUpload, PostBulkDelete, AddressSearchModal, Modal, GlobalLoading(로딩 표시),
              UserPhoto(회원 사진 3:4), PhotoInput(사진 파일 선택·검사), UserPhotoEditor(사진 바꾸기·기본 사진으로),
              PostTitleBadges(목록 제목 뒤 댓글 수·첨부 파일 클립)
    admin/    AdminLayout(LNB + Outlet), AdminHeader, UserStatusBadge
  types/      API 타입 (board.ts)         utils/       format, download, columnWidths + useResizableColumns(열 너비 조절), area(일반/어드민 주소),
                                                   photo(사진 주소·검사·미리보기)
  screens.ts  화면 ID 목록 (X-Screen-Id)   styles.css   전역 스타일
  assets/     images/*.svg + loading.gif(로딩 표시) + default-photo.png(회원 기본 사진), fonts/ (Noto Sans KR woff2, OFL)
frontend/tools/make_loading_gif.py   loading.gif 생성 스크립트 (Python + Pillow)
frontend/tools/make_default_photo.py default-photo.png 생성 스크립트 (서버·화면 두 곳에 같은 파일을 쓴다)
db/schema/    테이블 DDL (MySQL)          db/data/     테스트 데이터 (MySQL)
db/postgresql/schema/  PostgreSQL 테이블 DDL (FK 순서: user → post → comment → file → login_token → zipcode*)
db/migration/ 기존 DB 에 적용할 변경 SQL (V{yyyyMMdd}_{nn}__{설명}.sql)
db/postgresql/migration/  PostgreSQL 용 변경 SQL (2026.11.28 부터, db/migration 과 같은 파일 이름)
rule-config/  네이버 Checkstyle / Eclipse·IntelliJ 포맷터 규칙
.idea/        공유하는 IntelliJ 설정만 커밋 (codeStyles, checkstyle-idea, runConfigurations: Backend with MySQL / Backend with PostgreSQL / Frontend / Frontend + Backend with MySQL·PostgreSQL)
              실행 구성에 `JASYPT_ENCRYPTOR_PASSWORD` 를 넣지 않는다. (사용자 환경변수로 등록, README "MySQL / PostgreSQL 이중 DB")
test-api-*.http   IntelliJ HTTP Client API 테스트 (위에서부터 순서대로 실행)
```
- README 가 언급하는 `db/backup/`, `db/tools/`, ZIPDEV 루트의 `*.bat`, 2026.11.25 이전의 `db/migration/*.sql` 은 이 저장소에 없다. (사용자 로컬 환경)
- 대용량 덤프(`db/board.sql`, `db/data/tb_zipcode*.sql`)와 PC마다 다른 `.idea` 파일은 `.gitignore` 대상이다. 커밋하지 않는다.

## API 요약 (상세는 README)
| 경로 | 내용 | 로그인 |
|---|---|---|
| `POST /api/auth/v1/login`, `/logout`, `GET /me` | 로그인 세션 (`rememberMe` 면 자동 로그인 쿠키 발급, 로그아웃하면 폐기) | login·logout 불필요 |
| `POST /api/user/v1/signup`, `GET /users/{userId}`, `PUT /me` | 회원 가입(JSON / 사진과 함께 multipart), 회원 정보, 개인정보 수정(본인 이메일·주소·비밀번호) | signup 불필요 |
| `GET /api/user/v1/users/{userId}/photo`, `PUT/DELETE /me/photo` | 회원 사진 조회(이미지), 내 사진 변경(multipart)·기본 사진으로 | 필요 |
| `GET /api/zipcode/v1/addresses` | 도로명·지번 주소 검색 | 불필요 |
| `GET/POST /api/board/v1/posts`, `GET/PUT/DELETE /posts/{postId}` | 게시글 (등록은 JSON / multipart 둘 다, `parentPostId` 면 답글) | 필요 |
| `GET /posts/pinned` | 붙박이글 | 필요 |
| `POST /posts/{postId}/secret/verify` | 비밀글 비밀번호 확인 (맞으면 세션 동안 열람) | 필요 |
| `GET /posts/{postId}/files/{fileId}` | 첨부 파일 다운로드 | 필요 |
| `GET/POST /posts/{postId}/comments`, `PUT/DELETE /comments/{commentId}` | 댓글 | 필요 |
| `GET /posts/excel`, `GET /posts/excel/template`, `POST /posts/excel/upload`, `POST /posts/delete` | 관리자 전용 (서비스에서 검사) | 필요 (ADMIN) |
| `POST /api/auth/v1/admin/login` | 관리자 로그인 (관리자 아니면 403 `ADMIN_ONLY`, 세션 안 만듦) | 불필요 |
| `GET /api/admin/v1/users`, `GET/PUT /users/{userId}`, `POST /users/{userId}/unlock`, `PUT/DELETE /users/{userId}/photo` | 사용자 관리 (삭제 없음, 사진 변경·기본 사진으로) | 필요 (ADMIN, `AdminInterceptor`) |
- 로그인 없이 부르는 API 는 `SecurityConfig.PUBLIC_API` 에 모여 있다. 새 공개 API 는 여기에 추가하고, 나머지 `/api/**` 는 인증 필요다.
- 세션이 없는 `/api/**` 요청에 자동 로그인 쿠키가 있으면 `RememberMeFilter` 가 먼저 로그인 세션을 만든다. (`autoLogin = true`)
- 새 어드민 API 는 `/api/admin/{v1}/...` 아래에 둔다. `AdminInterceptor` 가 관리자만 통과시킨다.
- 엑셀 업로드는 검증 통과 후 `200 application/x-ndjson` 으로 진행 상황(`progress` / `done` / `error`)을 한 줄씩 보낸다.

## 빌드 / 검증 명령
```
gradle build                     # 백엔드 + React 빌드, 테스트, Checkstyle, Spotless → build/libs/board-0.0.1-SNAPSHOT.jar
gradle build -PskipFrontend      # 백엔드만
gradle build -PnodeHome=경로      # Node.js 위치 지정 (미지정 시 ../../bin/node* 자동 탐색, 없으면 PATH 의 npm)
gradle spotlessApply -PskipFrontend                                  # 자동 포맷팅
gradle spotlessCheck checkstyleMain checkstyleTest -PskipFrontend    # 컨벤션 검사 (Javadoc 규칙 포함)
gradle javadoc -PskipFrontend    # Javadoc 생성 + doclint 검사 (경고 1건이라도 있으면 실패, check 에 포함)
gradle test -PskipFrontend       # 단위 테스트
mvnw package [-DskipFrontend] [-DnodeHome=경로]   # Maven 으로 같은 결과물 → target/ (validate 단계 Checkstyle·Spotless, package 단계 javadoc 검사)
mvnw spotless:apply / mvnw spotless:check checkstyle:check
cd frontend && npm ci && npm run build   # tsc --noEmit + vite build → frontend/dist (커밋하지 않는다)
```
- Checkstyle 경고 1건(`maxWarnings = 0`), Spotless 위반 1건이라도 있으면 빌드가 실패한다. 꼭 필요한 곳만 `// @checkstyle:off` ~ `// @checkstyle:on`.
- 모든 파일은 LF 로 저장한다 (`.gitattributes` `eol=lf`, Spotless `lineEndings=UNIX`). `*.bat`, `*.cmd` 만 CRLF.

### Claude 클라우드 작업 환경의 제약
- `java`, `gradle`, `mvn` 은 설치되어 있지만 Maven Central, Gradle 배포 서버에 접근할 수 없다(프록시 403). 의존성을 받을 수 없으므로
  백엔드 컴파일·테스트·Checkstyle·Spotless 를 여기서 실행할 수 없다.
  - Java 를 고치면 컨벤션(아래)을 손으로 지키고, 사용자에게 `gradle spotlessCheck checkstyleMain checkstyleTest javadoc test -PskipFrontend` 실행을 요청한다.
- npm 레지스트리는 접근 가능하다. 프론트엔드를 고치면 push 전에 반드시 `npm ci && npm run build` 로 타입 체크·빌드를 통과시킨다.
- MySQL·PostgreSQL 이 없으므로 MyBatis SQL 은 실행해 보지 못한다. SQL 을 바꾸면 검증이 필요한 쿼리를 사용자에게 알린다.
  - PostgreSQL SQL·DDL 은 `pip install --break-system-packages pglast` 로 구문만 검사할 수 있다. (libpg_query 파서, 실행·형식 검사는 아님)

## 코딩 컨벤션 (네이버 Java 코딩 컨벤션)
- Java: 탭 들여쓰기(4칸), 한 줄 최대 120자, LF, 파일 끝 개행, 줄 끝 공백 없음, `*` import 금지, 사용하지 않는 import 금지
- import 순서: static → java → javax → org → net → com → 기타(io, jakarta, lombok …) → com.nhncorp → com.navercorp → com.naver, 그룹 사이 빈 줄
- 테스트 메서드는 한글 문장형 이름을 쓴다. (예: `다른_사용자의_게시글은_수정할_수_없다`, Checkstyle suppression 으로 테스트 소스만 허용)
- 모든 Java 클래스는 아래 헤더 Javadoc 을 갖는다. 기존 파일을 고치면 `@Modification` 표에 한 줄 추가한다. (날짜 `yyyy.MM.dd`, 작성자 `iwlee`, 열 맞춤 유지)
  ```java
  /**
   * BoardController.java
   * @Description
   * <pre>
   *     게시판 컨트롤러
   * </pre>
   * @Author iwlee
   * @Since 2026.11.02
   * @Modification
   * <pre>
   * ===========================================================
   * DATE              AUTHOR              NOTE
   * -----------------------------------------------------------
   * 2026.11.02        iwlee               최초 생성
   * </pre>
   */
  ```
- 주석·문서는 한국어 평서문(`~한다`)으로 쓰고, 설정값·제약의 이유를 적는다.
- 주석 작성 규칙 (README "주석 작성 규칙", Checkstyle + javadoc doclint 로 강제)
  - public·protected 메서드·생성자에는 Javadoc 을 단다. 첫 줄은 요약 문장(마침표로 끝), 이어서 모든 `@param`(제네릭은 `@param <T>` 도),
    반환값이 있으면 `@return`, checked 예외는 `@throws`. 태그 순서 `@param` → `@return` → `@throws` → `@see` → `@since` → `@deprecated`.
    `@Override` 메서드·단순 getter/setter 는 생략할 수 있다. public·protected 메서드 Javadoc 은 한 줄이어도 여러 줄 형식(`/**` 와 `*/` 를 따로)으로 쓴다.
    예) `/**` / ` * 두 정수 중 더 큰 값을 반환한다.` / ` * @param a 비교할 첫 번째 정수` / ` * @param b 비교할 두 번째 정수` / ` * @return ...` / ` */`
  - 메서드 안 주석은 한 줄이면 `//`, 두 줄 이상이면 `/* */` 블록 주석. 메서드 안에서 `/** */` 는 쓰지 않는다.
  - Javadoc 본문의 `<` `>` `&` 는 `{@code ...}` 또는 `&lt;` `&gt;` `&amp;`, 화살표는 `→`. 줄 첫머리 어노테이션 이름은 `{@code @Bean}` 처럼 쓴다.
    `{@link}` 는 있는 대상만, HTML 은 닫는 태그까지. 클래스 헤더 태그(`@Description` 등)는 javadoc 사용자 정의 태그로 등록되어 있다.
- XML 매퍼는 공백 4칸 들여쓰기. TypeScript 는 공백 2칸, 작은따옴표, 세미콜론, 여러 줄 인자 끝 쉼표.

## 백엔드 구현 규칙
- 계층: Controller → Service 인터페이스 → `service/impl/*ServiceImpl` → Mapper 인터페이스(`@Mapper`) + `sqlmap/**/*Mapper.xml`
  - 생성자 주입은 `@RequiredArgsConstructor` + `private final`. 로그는 `@Slf4j`.
  - API 경로는 `/api/{업무}/v1/...`, Swagger 는 `@Tag` / `@Operation` 을 붙인다.
- 응답: 성공은 `ApiResponse.ok(data)`, 오류는 `throw new BusinessException(ErrorCode.XXX, 인자...)` → `ExceptionAdvice` 가 `ApiErrorResponse`(code, message, errors[]) 로 바꾼다.
- 오류 코드를 추가하면
  1. `ErrorCode` 에 HTTP 상태와 함께 추가 (메시지 인자는 `/** {0}: ... */` 로 설명)
  2. `messages.properties` 와 `messages_en/_de/_fr/_zh/_ja.properties` 6개 모두에 `error.{코드명}` 추가
  3. `README.md` 와 `test-api-*.http` 의 해당 기능 설명·기대 응답 갱신
- 입력값 검증은 Bean Validation(`@Valid`) 을 쓰고, 메시지는 메시지소스(`valid.*`, `jakarta.validation.constraints.*.message`) 로 관리한다.
- 로그인 사용자: 컨트롤러는 `@AuthenticationPrincipal UserSessionVo`, 그 밖의 계층은 `SessionUtils.getUserSession()` / `SessionUtils.isAdmin()`.
  - 세션 정보는 HttpSession 속성 `USER_SESSION` 의 `UserSessionVo` 하나다. 권한(`USER_ROLE`)은 로그인 시점 값이다.
    세션은 `SessionUtils.startSession()` 으로만 시작한다. (기존 세션을 버리고 새 세션 ID 발급)
  - 관리자 권한 판단은 `SessionUtils.isAdmin()` / `UserSessionVo.isAdmin()` 이다. 자동 로그인 세션은 관리자 계정이라도 false 다.
    계정의 역할만 볼 때는 `isAdminRole()` 을 쓴다.
  - 권한 규칙은 서버에서 검사한다. (화면에서 버튼을 숨기는 것만으로 끝내지 않는다) 관리자 전용은 403 `ADMIN_ONLY`, 작성자 본인 아님은 403 `NOT_OWNER`.
  - 401 은 세션 없음 `LOGIN_REQUIRED`, 만료 `SESSION_EXPIRED` (`SessionAuthenticationEntryPoint`).
- 새 요청 헤더를 화면에서 보내면 `SecurityConfig.corsConfigurationSource` 의 허용 헤더에, 화면이 읽어야 하는 응답 헤더는 노출 헤더에 추가한다.
- 공통 컬럼: 테이블 VO 는 `BaseVo` 를 상속하고, SQL 에서 `CREATED_AT = NOW(), CREATED_BY = #{createdBy}` / `UPDATED_AT = NOW(), UPDATED_BY = #{updatedBy}` 만 쓴다.
  서비스에서 값을 넣지 않는다. (`CommonColumnInterceptor` 가 로그인 사용자 ID 로 채운다. 로그인 사용자가 없는 실행은 직접 넣는다)
- MyBatis SQL
  - SQL 은 `sqlmap/mysql` 과 `sqlmap/postgresql` 두 곳에 같은 id 로 둔다. 한쪽을 고치면 다른 쪽도 고친다. (매퍼 메서드를 추가하면 두 XML 모두)
    PostgreSQL 변환 규칙(README "MySQL → PostgreSQL 변환 규칙")
    - 대소문자 구분 없는 컬럼(USER_ID·CREATED_BY·UPDATED_BY·USER_NAME·EMAIL)은 CITEXT 이므로 바인딩 값은 `CAST(#{x} AS CITEXT)` 로 비교한다.
    - 검색은 `ILIKE`, 페이지는 `LIMIT #{size} OFFSET #{offset}`, NULL 정렬은 `NULLS FIRST/LAST` 로 MySQL 과 맞춘다.
    - 이름은 따옴표 없는 대문자로 쓴다. (PostgreSQL 카탈로그에는 소문자로 저장된다) `useGeneratedKeys` 에 `keyColumn` 을 적지 않는다.
  - 값 바인딩에 `${}` 를 쓰지 않는다. 정렬 컬럼·방향 같은 동적 SQL 은 `<choose>` 로 고정 값만 출력한다.
    예외는 `<include><property name="alias" value="D"/></include>` 처럼 매퍼 안에서 고정한 `<sql>` 조각 속성(`${alias}`)뿐이다. (`ZipcodeMapper.xml`)
  - 게시글은 논리 삭제다. 게시글을 읽는 모든 쿼리(목록·건수·붙박이글·상세·엑셀·댓글·첨부 다운로드·답글)에 `DELETED_YN = 'N'` 조건을 넣는다.
  - 비밀글(`SECRET_YN`, `SECRET_PASSWORD` bcrypt)은 본문·댓글·첨부 파일을 읽는 모든 경로에서 `canReadWithoutPassword` 로 검사하고,
    내용 검색은 `sqlContentSearchable` 로 작성자·관리자에게만 비밀글 본문을 검색한다. 비밀번호는 응답에 넣지 않는다(`WRITE_ONLY`).
  - 답글은 `TB_BOARD_POST.PARENT_POST_ID`(1단계). 목록은 원글 바로 아래에 답글 행을 펼쳐 원글 + 답글 행 수로 페이지를 자르고(`selectPosts`),
    총 건수도 원글 + 답글이다. 붙박이글의 답글은 원글들의 ID 로 한 번에 읽어 `replies` 에 붙인다. (원글마다 조회하지 않는다)
  - SQL 키워드·테이블·컬럼은 대문자, 테이블 별칭(P, U …)을 쓴다. `map-underscore-to-camel-case` 로 VO 에 매핑된다.
  - 존재 여부는 건수(COUNT) 대신 `EXISTS` 로 조회한다. 동시성 한도 검사는 `SELECT ... FOR UPDATE` 로 잠근다. (붙박이글 5개)
    PostgreSQL 은 갭 잠금이 없으므로 건수 조회 전에 `lockPinnedPosts`(`PG_ADVISORY_XACT_LOCK`)를 따로 부른다. (MySQL 은 `SELECT 1`)
  - 다건 INSERT 는 `MyBatisBatchExecutor`(`ExecutorType.BATCH`)를 쓴다. (`rewriteBatchedStatements=true` 로 한 문장이 된다)
  - BLOB(`TB_BOARD_USER.PHOTO`, PostgreSQL 은 BYTEA)은 `byte[]` 로 주고받고(`jdbcType` 생략 → `ByteArrayTypeHandler`), 목록·상세 조회에 넣지 않고 전용 쿼리(`selectPhoto`)로만 읽는다.
    매퍼 반환형을 `byte[]` 로 두지 않는다. MyBatis 가 배열 반환을 여러 행 조회로 처리해 `argument type mismatch` 가 나므로 `Optional<byte[]>` 로 감싼다.
- 엑셀: `ExcelUtils` + VO 필드/getter 의 `@ExcelColumn`. 상위 클래스 필드는 하위 VO 에서 getter 를 재정의해 붙인다. (`BoardPostVo.getCreatedAt`)
- 설정값은 `application.yml` 의 `board.*` + `base/properties/Board*Properties` 로 받는다.
  설정 그룹(`board.{그룹}`)마다 record 하나를 두고, 쓰는 클래스는 필요한 그룹만 주입받는다. (`@ConfigurationPropertiesScan` 이 등록한다)
  `base/config` 에는 `@Configuration` 인 `*Config` 클래스만 둔다.
- 하드코딩한 상수는 프론트엔드와 같은 값이어야 하는 경우 양쪽에 주석으로 연결한다.
  (예: `BoardServiceImpl.MAX_PINNED_POSTS` ↔ `frontend/src/types/board.ts` 의 `MAX_PINNED_POSTS`)
- 의존성을 바꾸면 `build.gradle` 과 `pom.xml`(버전은 `<properties>`) 을 같이 고친다.
- DB 접속 정보: local / dev 는 Jasypt `ENC(...)` (실행 시 `JASYPT_ENCRYPTOR_PASSWORD` 필요, 원본은 주석으로 둔다),
  prod 는 환경변수 `BOARD_DB_URL` / `BOARD_DB_USERNAME` / `BOARD_DB_PASSWORD`. 평문 비밀번호나 암호화 키를 커밋하지 않는다.

## 프론트엔드 구현 규칙
- API 호출은 `api/client.ts` 의 axios 인스턴스(게시판 `client`, `authClient`, `userClient`, `zipcodeClient`, `adminClient`)만 쓴다.
  401 처리(로그인 화면으로 이동), 화면 ID 헤더, 오류 본문 해석, 요청 중 로딩 표시(GlobalLoading)가 여기에 모여 있다.
  - 모든 요청에 로딩 표시가 뜬다. 자체 진행 표시가 있는 요청만 axios 설정에 `showLoading: false` 를 준다. (예: 엑셀 업로드)
  - 오류 메시지는 `toErrorMessage(error)`, 칸별 오류는 `toFieldErrors(error)`, 오류 코드(`ErrorCode`)는 `toErrorCode(error)` 로 꺼낸다.
- API 응답·요청 타입은 `types/board.ts` 에 두고 백엔드 VO 와 필드명을 맞춘다.
- 화면(라우트)을 추가하면 `App.tsx` 라우트(로그인 필요 화면은 `guard(...)`)와 `screens.ts` 의 화면 ID 목록을 함께 추가한다.
  `screens.ts` 는 위에서부터 처음 맞는 경로를 쓰므로 고정 경로를 변수 경로보다 먼저 둔다.
  - 현재 화면 ID: `LOGIN`, `USER-SIGNUP`, `USER-DETAIL`, `USER-MY-INFO`, `BOARD-LIST`, `BOARD-POST-NEW`, `BOARD-POST-EDIT`, `BOARD-POST-REPLY`, `BOARD-POST-SECRET`, `BOARD-DETAIL`,
    `ADMIN-LOGIN`, `ADMIN-HOME`, `ADMIN-POST-LIST`, `ADMIN-POST-NEW`, `ADMIN-POST-EDIT`, `ADMIN-POST-REPLY`, `ADMIN-POST-SECRET`, `ADMIN-POST-DETAIL`, `ADMIN-USER-LIST`, `ADMIN-USER-DETAIL`
    (README "요청 추적 ID" 절에도 같은 목록이 있다)
- 어드민 화면
  - 라우트는 `App.tsx` 의 `/admin` 아래(`RequireAdmin` + `AdminLayout`)에 두고, 메뉴는 `AdminLayout` 의 `MENUS` 에 추가한다.
  - HashRouter 이므로 실제 주소는 `/#/admin`. `/admin` 으로 들어오면 `vite.config.ts`(개발)와 `WebConfig.addViewControllers`(운영)가 `/#/admin` 으로 보낸다.
  - 일반 게시판과 같이 쓰는 화면(게시글 상세·글쓰기·수정)은 주소를 하드코딩하지 않고 `useBoardPaths()`(`utils/area.ts`)로 만든다.
  - 관리자 권한을 쓰는 버튼(다른 사람 글·댓글 수정·삭제 등)은 `useAuth().adminMode`(관리자 + 어드민 화면)일 때만 보여 준다.
    일반 게시판에서는 관리자도 일반 사용자와 같은 화면을 본다. 관리자 전용 기능은 일반 게시판 화면에 넣지 않는다.
- 이미지는 `assets/images/*.svg` (애니메이션인 로딩 표시만 `loading.gif`, `frontend/tools/make_loading_gif.py` 로 다시 만든다), 폰트는 `assets/fonts/` (Noto Sans KR). 스타일은 `styles.css` 한 곳.
- 화면에 이메일 주소를 보여 줄 때는 예외 없이 `components/EmailLink` 로 `mailto:` 링크를 만든다. (입력 칸은 제외)
- 브라우저 저장소 키는 `board.` 접두어를 쓴다. (예: `board.rememberedLoginId`)
- `tsconfig` 가 `strict`, `noUnusedLocals`, `noUnusedParameters` 이므로 사용하지 않는 변수·인자를 남기지 않는다.

## DB
- 스키마: `db/schema/*.sql` (TB_BOARD_POST, TB_BOARD_COMMENT, TB_BOARD_FILE, TB_BOARD_USER, TB_BOARD_LOGIN_TOKEN, TB_ZIPCODE, TB_ZIPCODE_JIBUN, TB_ZIPCODE_LEGAL_DONG)
  - TB_BOARD_LOGIN_TOKEN 은 로그인 수단이라 공통 컬럼이 없고 사용자 삭제 시 함께 지워진다(ON DELETE CASCADE). 토큰은 SHA-256 해시만 저장한다.
- 사용자 ID(`TB_BOARD_USER.USER_ID`, VARCHAR(30) PK, 대소문자 구분 없음)가 로그인 ID 이며 모든 `CREATED_BY` / `UPDATED_BY` 가 이 값이다.
  비밀번호는 `{bcrypt}` 접두어 해시(`DelegatingPasswordEncoder`). 샘플 데이터 사용자 비밀번호는 모두 `1`.
- 테이블·컬럼을 바꾸면 `db/schema`(MySQL)와 `db/postgresql/schema`(PostgreSQL) DDL 을 함께 갱신하고, 기존 DB 에 적용할 마이그레이션 SQL 을 `db/migration/V{yyyyMMdd}_{nn}__{설명}.sql` 형식으로 함께 만든다.
  PostgreSQL 용은 같은 이름으로 `db/postgresql/migration/` 에 둔다.
  (예: `V20261111_01__post_soft_delete.sql`) 필요하면 `db/data` 테스트 데이터도 맞춘다.

## 문서 갱신
- 기능·API·오류 코드·설정이 바뀌면 `README.md` 의 해당 절을 같은 커밋에서 고친다.
- API 가 바뀌면 `test-api-board.http` / `test-api-user.http` / `test-api-zipcode.http` / `test-api-admin.http` / `test-api-auth.http` 의 요청과 기대 응답 `(코드 오류코드)` 도 고친다.
- 엑셀 업로드 규칙이 바뀌면 `src/test/resources/excel/upload/README.md` 의 예상 결과도 고친다.
- 구조·규칙·빌드 방법이 바뀌면 이 `CLAUDE.md` 도 고친다.
