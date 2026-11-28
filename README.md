# board

게시판(게시글 CRUD + 최대 6단계 댓글) 샘플 프로젝트. Spring Boot REST API(8080) + React(Vite) 구성.

## 폴더
- `src/` 백엔드 (Spring Boot 3 / MyBatis / MySQL 9.x 또는 PostgreSQL 18.x, 아래 "MySQL / PostgreSQL 이중 DB")
- `frontend/` React + TypeScript (Vite)
- `db/` board-db 스키마와 테스트 데이터 SQL (`db/tools`: 데이터 생성기)
  - MySQL : `db/schema`, `db/data`, `db/migration` / PostgreSQL : `db/postgresql/schema`, `db/postgresql/migration`
    (마이그레이션은 같은 파일 이름으로 DB 마다 둔다. 2026.11.28 부터)
  - 도로명주소(우편번호) 기준 데이터 `TB_ZIPCODE` / `TB_ZIPCODE_JIBUN` : 원본 zip 을 받아 `db/tools/zipcode_sql.py` 로 적재한다. (`db/tools/README.md`)

## 실행 순서
1. MySQL 기동 (`mysql-start.bat`) 후 ZIPDEV 루트에서 `board-db-init.bat` 실행
2. IDE에서 `com.example.BoardApplication` 실행 (http://localhost:8080, Swagger: /api/swagger)
3. ZIPDEV 루트에서 `frontend-start.bat` 실행 후 http://localhost:9090 접속 (`frontend/vite.config.ts` 의 `server.port`, 포트가 사용 중이면 실행 실패)
   - 어드민(관리자 화면) : http://localhost:9090/admin → `#/admin` 관리자 로그인 (아래 "어드민" 절)

## 프로파일별 운영 구성
이 프로젝트는 개발 표준·예제 코드를 보여 주는 샘플이다. 프로파일은 다음과 같이 운영한다. (`application.yml`, 기본 `local`)

| | local | dev | prod |
|---|---|---|---|
| 용도 | 개발자 PC. `D:\ZIPDEV` 압축 개발 환경(IntelliJ, MySQL 바이너리·테스트 데이터 포함)을 풀어 바로 실행 | 개발 서버 (CentOS 등) | 운영 서버 |
| 실행 | IntelliJ `BoardApplication` + `frontend-start.bat`(Vite 9090) | `java -jar board-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev` | `java -jar board-0.0.1-SNAPSHOT.jar --spring.profiles.active=prod` (Nginx 뒤) |
| 접속 주소 | `http://localhost:9090` | `http://{서버 IP}:8080` (예: `http://192.168.0.24:8080`) | `https://board.architeer.pe.kr` |
| DB | ZIPDEV 의 로컬 MySQL (`-Dusedb=postgresql` 이면 로컬 PostgreSQL) | 외부 MySQL 서버 (또는 PostgreSQL) | 외부 MySQL 서버 (또는 PostgreSQL) |
| DB 접속 정보 | Jasypt `ENC(...)` (`JASYPT_ENCRYPTOR_PASSWORD`) | Jasypt `ENC(...)` (`JASYPT_ENCRYPTOR_PASSWORD`) | 환경변수 `BOARD_DB_URL` / `BOARD_DB_USERNAME` / `BOARD_DB_PASSWORD` |
| 화면과 API | 다른 출처(9090 → 8080), CORS 허용(`board.cors.allowed-origins`) | 같은 출처(jar 가 화면까지 제공) | 같은 출처(Nginx → jar) |
| 쿠키 Secure | 붙이지 않음 (HTTP) | 붙이지 않음 (HTTP) | 붙임 (HTTPS) |

- Vite 개발 서버(9090)는 local 에서만 쓴다. dev/prod 는 `gradle build` 로 만든 jar 하나가 8080 에서 화면(React 빌드 결과)과 API 를 함께 제공하므로 따로 띄우지 않는다.
- 쿠키 Secure : HTTP 로 접속하는 local(localhost)·dev(IP) 에 Secure 쿠키를 내려 주면 브라우저가 저장하지 않는다. (localhost 는 예외로 허용되지만 IP 는 아니다)
  - 세션 쿠키(JSESSIONID)는 prod 만 `server.servlet.session.cookie.secure: true` 다.
  - 자동 로그인 쿠키(`BOARD_REMEMBER_ME`)는 요청이 HTTPS 일 때만 Secure 를 붙이므로 프로파일 설정이 없다. (아래 "자동 로그인" 절)
- prod 는 Nginx 가 HTTPS 를 처리하고 jar 에는 HTTP 로 넘긴다. 그래서 prod 프로파일은 `server.forward-headers-strategy: native` 로 Nginx 가 넘겨 준 헤더를 반영한다.
  - `X-Forwarded-Proto` → HTTPS 로 판단(`request.isSecure()`), 리다이렉트(`/admin` → `/#/admin`)도 `https://` 로 나간다.
  - `X-Forwarded-For` → 로그인 로그·세션의 접속 IP 가 Nginx 가 아니라 실제 클라이언트 IP 가 된다.
  - 내부망(10.x, 192.168.x, 172.16~31.x, 127.x 등) 주소의 프록시 헤더만 믿는다. Nginx 가 다른 주소면 `server.tomcat.remoteip.internal-proxies` 를 지정한다.
- Nginx 설정 예 (`board.architeer.pe.kr`, jar 는 같은 서버의 8080)

      server {
          listen 80;
          server_name board.architeer.pe.kr;
          return 301 https://$host$request_uri;
      }

      server {
          listen 443 ssl;
          http2 on;
          server_name board.architeer.pe.kr;
          ssl_certificate     /etc/letsencrypt/live/board.architeer.pe.kr/fullchain.pem;
          ssl_certificate_key /etc/letsencrypt/live/board.architeer.pe.kr/privkey.pem;

          # 첨부 파일·엑셀 업로드 (spring.servlet.multipart.max-request-size 100MB, Nginx 기본은 1MB)
          client_max_body_size 100m;

          location / {
              proxy_pass http://127.0.0.1:8080;
              proxy_set_header Host              $host;
              proxy_set_header X-Forwarded-For   $proxy_add_x_forwarded_for;
              proxy_set_header X-Forwarded-Proto $scheme;
              # 엑셀 업로드는 처리 중 진행 상황을 계속 보내므로 넉넉히 기다린다. (응답의 X-Accel-Buffering: no 로 버퍼링하지 않는다)
              proxy_read_timeout 300s;
          }
      }

## MySQL / PostgreSQL 이중 DB
같은 jar 로 MySQL 9.x 와 PostgreSQL 18.x 중 하나에 접속한다. 실행할 때 사용 DB 를 고르고, 지정하지 않으면 MySQL 이다.

    java -Dusedb=postgresql -jar board-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev   # PostgreSQL
    java -jar board-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev                      # MySQL (기본)

- 사용 DB 는 JVM 시스템 속성 `-Dusedb` 또는 환경변수 `USEDB` 로 준다. 값은 소문자 `mysql` / `postgresql` 뿐이고, 다른 값이면 기동하지 않는다.
  (`application.yml` 의 `board.database.type: ${usedb:mysql}`, 검증은 `BoardDatabaseProperties`) 기동 완료 로그에 `database=` 로 남는다.
  - IntelliJ 실행 구성(`.idea/runConfigurations`)은 DB 별로 나뉘어 있다. VM options 에 `-Dusedb=mysql` / `-Dusedb=postgresql` 이 들어 있다.
    `Backend with MySQL`, `Backend with PostgreSQL`, `Frontend`(Vite, ZIPDEV 의 `bin/node-v26.13.0-win-x64` Node.js),
    `Frontend + Backend with MySQL`, `Frontend + Backend with PostgreSQL`(둘을 함께 실행)
  - Jasypt 키(`JASYPT_ENCRYPTOR_PASSWORD`)는 실행 구성에 넣지 않는다. 실행 구성은 커밋되므로 키가 저장소에 남기 때문이다.
    PC 마다 Windows 사용자 환경변수로 한 번 등록하고 IntelliJ 를 다시 시작한다. 키는 저장소가 아닌 별도 경로로 받는다.

        setx JASYPT_ENCRYPTOR_PASSWORD "<키>"

    명령 기록에 키를 남기지 않으려면 "시스템 속성 → 환경 변수" 창에서 등록한다.
- 이 값으로 정해지는 것
  - 매퍼 XML : `mybatis.mapper-locations: classpath:sqlmap/${board.database.type}/**/*.xml` → `sqlmap/mysql/` 또는 `sqlmap/postgresql/` 만 읽는다.
  - 접속 정보 : local/dev 는 `board.datasource.{mysql|postgresql}.url/username/password` 중 사용 DB 의 것을 `spring.datasource` 가 가져다 쓴다.
    prod 는 DB 와 관계없이 `BOARD_DB_URL` / `BOARD_DB_USERNAME` / `BOARD_DB_PASSWORD` 이므로 URL 이 가리키는 DB 와 `-Dusedb` 를 맞춘다.
    JDBC 드라이버는 URL 로 고른다. (`driver-class-name` 을 두지 않는다. local/dev 는 P6Spy 가 `jdbc:p6spy:` 뒤의 URL 로 실제 드라이버를 고른다)
- 매퍼 인터페이스(Java)는 하나다. 같은 namespace·id 의 SQL 을 `sqlmap/mysql/{base,board}/*.xml` 과 `sqlmap/postgresql/{base,board}/*.xml` 에 따로 둔다.
  SQL 을 고치면 두 폴더를 함께 고친다. (MyBatis `databaseId` 로 한 파일에 섞지 않은 이유 : DB 별 SQL 을 파일 단위로 비교·검토하기 쉽고, 한쪽만 고친 것이 눈에 띈다)
- PostgreSQL 접속 정보 (local/dev) : URL 은 `application.yml` 에 있고, 사용자·비밀번호는 환경변수 `BOARD_PG_USERNAME`(기본 `board`) / `BOARD_PG_PASSWORD` 로 준다.
  평문 비밀번호를 커밋하지 않는다. 정해지면 MySQL 처럼 Jasypt `ENC(...)` 로 바꾼다.

### PostgreSQL 설치
1. 데이터베이스와 사용자를 만든다. (psql, 관리자 계정)

       CREATE USER board WITH PASSWORD '비밀번호';
       CREATE DATABASE board_db OWNER board ENCODING 'UTF8' TEMPLATE template0;

2. `board_db` 에 `board` 로 접속해 `db/postgresql/schema/` 의 DDL 을 FK 순서대로 실행한다.
   `tb_board_user.sql` → `tb_board_post.sql` → `tb_board_comment.sql` → `tb_board_file.sql` → `tb_board_login_token.sql` →
   `tb_zipcode.sql` → `tb_zipcode_jibun.sql` → `tb_zipcode_legal_dong.sql`
   - `tb_board_user.sql` 이 `CREATE EXTENSION IF NOT EXISTS CITEXT` 를 실행한다. 확장을 만들 권한이 없으면 관리자 계정으로 먼저 실행한다.
3. 데이터는 MySQL 에서 옮긴다. (예정) IDENTITY 컬럼은 ID 를 그대로 넣은 뒤 시퀀스를 최대값으로 맞춘다. (`tb_board_post.sql` 주석)

### MySQL → PostgreSQL 변환 규칙
DDL·SQL 은 MySQL 과 같이 따옴표 없는 대문자로 쓴다. PostgreSQL 은 따옴표 없는 이름을 소문자로 저장하므로 카탈로그(psql `\d`)에는 소문자로 보이지만
SQL 에서는 대소문자와 관계없이 같은 이름이다. 따옴표(`"TB_BOARD_USER"`)로 감싸면 다른 이름이 되므로 감싸지 않는다. 결과 컬럼 이름도 소문자로 오지만
MyBatis 매핑(`map-underscore-to-camel-case`, resultMap)은 대소문자를 구분하지 않는다.

| 항목 | MySQL 9.x | PostgreSQL 18.x |
|---|---|---|
| 대소문자 구분 없는 ID (`USER_ID`, `CREATED_BY`, `UPDATED_BY`) | `ascii_general_ci` | `CITEXT` + 길이 CHECK. 바인딩 값과 비교할 때 `CAST(#{userId} AS CITEXT)` |
| 대소문자 구분 없이 유일 (`USER_NAME`, `EMAIL`) | 기본 콜레이션 `utf8mb4_0900_ai_ci` | `CITEXT` |
| 코드·해시·파일 이름 (`ascii_bin`) | `ascii_bin` | `VARCHAR`/`CHAR` + `COLLATE "C"` |
| 제목·내용·사용자 검색 | `LIKE` (`_ci` 콜레이션) | `ILIKE` |
| 자동 증가 키 | `AUTO_INCREMENT` | `GENERATED BY DEFAULT AS IDENTITY` (`useGeneratedKeys` 에 `keyColumn` 을 적지 않는다) |
| 일시 | `DATETIME` | `TIMESTAMP(0)` |
| 1바이트 정수 / 부호 없는 정수 | `TINYINT` / `INT UNSIGNED` | `SMALLINT` / `INTEGER` + CHECK (`>= 0`) |
| 사진 | `MEDIUMBLOB` | `BYTEA` + 크기 CHECK |
| 본문 | `TEXT` (64KB) | `TEXT` + 크기 CHECK (64KB) |
| 사진 버전 (`PHOTO_VERSION`) | `UNIX_TIMESTAMP(...)` | `CAST(EXTRACT(EPOCH FROM ...) AS BIGINT)` |
| 페이지 | `LIMIT offset, size` | `LIMIT size OFFSET offset` |
| 정렬의 NULL 위치 | NULL 이 가장 작다 | NULL 이 가장 크다 → `ASC NULLS FIRST` / `DESC NULLS LAST` 로 MySQL 과 맞춘다 |
| 주소 이름 앞부분 일치 인덱스 | 일반 인덱스 | `varchar_pattern_ops` 인덱스 |
| FK 컬럼 인덱스 | FK 를 만들면 자동 | `CREATE INDEX` 로 직접 (MySQL 과 같은 이름) |
| 주석 | 컬럼 `COMMENT '...'` | `COMMENT ON TABLE/COLUMN` |
| 붙박이글 5개 한도 잠금 | `SELECT ... FOR UPDATE` (갭 잠금) | `lockPinnedPosts` 의 `PG_ADVISORY_XACT_LOCK` 을 먼저 잡고 건수를 센다 |
| 댓글 트리 삭제 | `ORDER BY` 로 자식부터 지운다 (FK 를 행마다 검사) | `ORDER BY` 없음 (FK 를 문장 끝에서 검사) |
| `UPDATE ... SET A = ..., B = (A 를 쓰는 식)` | 왼쪽부터 바뀐 값을 쓴다 | 모두 바뀌기 전 값을 쓴다 (`AuthMapper.updateLoginFail` 주석) |
| Batch INSERT 묶기 | URL·속성 `rewriteBatchedStatements=true` | URL `reWriteBatchedInserts=true` |

- 붙박이글 잠금 : PostgreSQL 은 `FOR UPDATE` 가 이미 있는 행만 잠그고(갭 잠금 없음), READ COMMITTED 는 문장마다 새 스냅샷을 본다.
  그래서 같은 문장에서 잠금과 건수 조회를 함께 하지 않고, 잠금(`lockPinnedPosts`)을 먼저 끝낸 뒤 다음 문장에서 건수를 센다.
  권고 잠금은 트랜잭션이 끝날 때 풀린다. MySQL 의 `lockPinnedPosts` 는 아무것도 하지 않는 `SELECT 1` 이다.

## API 테스트 (IntelliJ IDEA HTTP Client)
- `test-api-board.http` 게시판(게시글·댓글·첨부·권한·삭제 제약·관리자 엑셀/여러 건 삭제), `test-api-user.http` 회원 가입·회원 정보, `test-api-zipcode.http` 도로명주소 검색,
  `test-api-admin.http` 어드민(관리자 로그인·사용자 관리·로그인 실패 잠금/해제), `test-api-auth.http` 자동 로그인(로그인 상태 유지)
- 각 파일을 위에서부터 순서대로 실행한다. 요청 제목의 `(코드 오류코드)` 가 기대 응답이다. (예: `(403 NOT_OWNER)`)
- 실행할 때마다 게시글(엑셀 업로드 10건 포함)과 회원이 등록된다. 시험 회원 정리 SQL 은 `test-api-user.http` 머리말 참고

## 로그인 세션
- 사용자 ID(`TB_BOARD_USER.USER_ID`, PK)가 곧 로그인 ID다. (VARCHAR(30), 대소문자 구분 없음)
  게시글·댓글·첨부 파일·사용자의 `CREATED_BY` / `UPDATED_BY` 도 이 값이다. (2026.11.12 일련번호에서 변경 : `db/migration/V20261112_02__user_id_login_id.sql`)
  - 로그인 요청 : `POST /api/auth/v1/login` `{ "userId": "system", "password": "1" }`
  - 사용자 ID 는 바꿀 수 없다. (PK 이고 모든 등록자·수정자 컬럼이 참조한다)
- 로그인(`#/login`)·회원 가입(`#/signup`) 화면을 뺀 모든 화면과 `/api/**` 는 로그인 세션이 필요하다. 샘플 데이터의 기존 사용자 비밀번호는 모두 `1` (예: `system` / `1`)
  - 비밀번호 초기화 SQL: `db/migration/V20261109_01__login_password.sql` (`{bcrypt}` 해시)
- API: `POST /api/auth/v1/login`, `POST /api/auth/v1/logout`, `GET /api/auth/v1/me`, 관리자 로그인 `POST /api/auth/v1/admin/login` (아래 "어드민" 절)
- 로그인 화면에는 아이디/비밀번호 기본값이 없다. 사용자가 직접 입력한다.
  - `ID 기억하기`(기본 체크)로 로그인하면 그 아이디를 브라우저 localStorage(`board.rememberedLoginId`)에 저장해 다음에도 채운다. 체크를 풀고 로그인하면 지운다.
  - `로그인 상태 유지`(기본 해제)로 로그인하면 자동 로그인한다. (아래 "자동 로그인" 절)
- 세션이 없으면 401 `LOGIN_REQUIRED`, 세션 쿠키는 있으나 만료되었으면 401 `SESSION_EXPIRED`. 프론트엔드는 이 메시지를 보여 주며 로그인 화면으로 보낸다.
- 세션 유효 시간: `server.servlet.session.timeout` (기본 30m)
- 게시글/댓글 수정·삭제는 작성자(`CREATED_BY`) 본인 또는 관리자(`USER_ROLE = ADMIN`)만 가능하다. 그 밖에는 403 `NOT_OWNER`. 화면에서도 수정 가능한 글에만 수정/삭제 버튼을 보여 준다.
  - 일반 게시판 화면에서는 관리자도 본인 글에만 수정/삭제 버튼이 보인다. 다른 사람의 글·댓글은 어드민 게시글 관리(`#/admin/posts`)에서 수정·삭제한다. (서버 권한 규칙은 같다)
  - 관리자가 수정하면 `UPDATED_BY` 는 관리자 ID 로 남는다.
  - 댓글이 달린 게시글은 삭제할 수 없다(409 `POST_HAS_COMMENTS`). 단, 관리자는 삭제할 수 있다. (논리 삭제이므로 댓글은 지우지 않는다)
  - 답글이 달린 게시글도 삭제할 수 없다(409 `POST_HAS_REPLY_POSTS`). 관리자가 지우면 답글도 함께 지운다. (아래 "답글" 절)
  - 하위 댓글이 있는 댓글은 삭제할 수 없다(409 `COMMENT_HAS_REPLIES`). 단, 관리자는 하위 댓글까지 함께 삭제한다.
  - 권한은 로그인 시점의 `USER_ROLE` 이다. DB 에서 권한을 바꾸면 다시 로그인해야 반영된다. (자동 로그인은 그때의 DB 값으로 세션을 만든다)
  - 관리자라도 자동 로그인으로 만든 세션에서는 관리자 권한을 쓸 수 없다. (아래 "자동 로그인" 절)
- 세션 정보는 `UserSessionVo` 하나로 HttpSession(`USER_SESSION`)에 보관하고, 요청마다 Spring Security 인증 주체가 된다.
  - 컨트롤러: `@AuthenticationPrincipal UserSessionVo`, 그 밖의 계층: `SessionUtils.getUserSession()`
- 공통 컬럼 `CREATED_BY` / `UPDATED_BY` 는 자동으로 채운다.
  - 테이블 VO 가 `BaseVo` 를 상속하고, SQL 에서 `#{createdBy}` / `#{updatedBy}` 만 쓰면 된다. (서비스에서 값을 넣지 않는다)
  - MyBatis 플러그인 `CommonColumnInterceptor` 가 INSERT/UPDATE/DELETE 직전에 로그인 사용자 ID 로 채운다. 요청 본문의 값은 무시된다.
  - `@Param` 만 쓰는 매퍼 메서드에서도 `#{updatedBy}` 를 쓸 수 있다. 로그인 사용자가 없는 실행(배치 등)은 직접 넣어야 한다.

## 자동 로그인 (로그인 상태 유지)
- 로그인 화면에서 `로그인 상태 유지`를 체크하고 로그인하면, 브라우저를 닫거나 세션이 만료돼도 `board.auth.remember-me-days`(기본 14일) 동안 다시 로그인하지 않아도 된다.
  - API : `POST /api/auth/v1/login` `{ "userId": "bear83", "password": "1", "rememberMe": true }` → 응답에 자동 로그인 쿠키 `BOARD_REMEMBER_ME`
  - 자동 로그인할 때마다 유지 기간이 다시 늘어난다. `remember-me-days: 0` 이면 자동 로그인을 쓰지 않는다. (`BoardAuthProperties`)
- 동작 : 세션은 지금처럼 서버(HttpSession)에 두고, 세션이 없는 API 요청에 자동 로그인 쿠키가 있으면 서버가 새 로그인 세션을 만든다. (`RememberMeFilter`)
  - 화면은 따로 할 일이 없다. 앱이 시작할 때 부르는 `GET /api/auth/v1/me` 도 쿠키로 로그인되므로 로그인 화면을 거치지 않는다.
  - 자동 로그인 세션은 응답 `UserSessionVo.autoLogin = true` 다. 계정 상태·권한은 그때의 DB 값을 쓴다.
- 쿠키 : `BOARD_REMEMBER_ME = "시리즈:토큰"` (둘 다 32바이트 무작위 값), `HttpOnly`, `SameSite=Lax`, `Path=/api`, 유지 기간 `remember-me-days`
  - `Secure` 는 요청이 HTTPS 일 때만 붙인다. (`RememberMeCookies`, 위 "프로파일별 운영 구성" 절)
- 토큰 저장 : `TB_BOARD_LOGIN_TOKEN` (`db/schema/tb_board_login_token.sql`, 기존 DB 는 `db/migration/V20261125_01__login_token.sql`)
  - DB 에는 토큰의 SHA-256 해시만 저장한다. DB 가 유출돼도 쿠키를 만들 수 없다.
  - 자동 로그인할 때마다 토큰을 새 값으로 바꾼다. 시리즈는 맞는데 토큰이 다르면 누군가 쿠키를 복제해 먼저 쓴 것으로 보고 그 사용자의 토큰을 모두 지운다. (모든 기기에서 다시 로그인)
  - 세션이 끊긴 직후 화면이 동시에 여러 요청을 보내는 경우를 위해, 토큰을 바꾼 뒤 30초 동안은 직전 토큰도 받는다.
  - 사용자를 삭제하면 토큰도 함께 지워진다. (`ON DELETE CASCADE`) 만료된 토큰은 그 사용자가 다음에 로그인 상태 유지로 로그인할 때 정리한다.
- 자동 로그인이 풀리는 경우 : 로그아웃, `로그인 상태 유지` 없이 다시 로그인, 유지 기간 만료, 계정이 잠김·탈퇴(그 사용자의 토큰을 모두 지운다), 쿠키 복제 의심
- 관리자 : 자동 로그인 세션은 관리자 계정이라도 관리자 권한을 쓸 수 없다. (`UserSessionVo.isAdmin()` = 관리자 && 자동 로그인 아님)
  - 어드민에 들어가면 관리자 로그인 화면에서 비밀번호를 다시 입력해야 한다. 어드민 API 는 403 `ADMIN_REAUTH_REQUIRED`
  - 쿠키를 탈취당해도 관리자 기능은 쓸 수 없게 하려는 것이다. 관리자 로그인은 자동 로그인 쿠키를 발급하지 않는다.
  - 관리자 로그인 때 자동 로그인 쿠키가 다른 사용자 것이면 지우고, 같은 사용자 것이면 일반 게시판 자동 로그인을 위해 남겨 둔다.

## 로그인 실패 잠금
- 비밀번호가 틀리면 `TB_BOARD_USER.LOGIN_FAIL_CNT` 가 1 늘고, 연속 `board.auth.max-login-fail`(기본 5)회에 이르면 정상(`ACTIVE`) 계정이 잠긴다(`USER_STATUS = LOCKED`).
  - 응답은 그때까지 똑같이 401 `LOGIN_FAILED` 이고, 잠긴 뒤에는 비밀번호가 맞아도 403 `ACCOUNT_UNAVAILABLE` 이다.
  - 로그인에 성공하면 `LOGIN_FAIL_CNT` 는 0 으로 돌아간다. `max-login-fail: 0` 이면 잠그지 않는다. (`BoardAuthProperties`, `sqlmap/{mysql,postgresql}/base/AuthMapper.xml` 의 `updateLoginFail`)
- 잠금 해제는 어드민 사용자 관리에서 한다. (아래 "어드민" 절)

## 어드민 (관리자 화면, /admin)
- 주소 : http://localhost:9090/admin (운영 jar 는 http://localhost:8080/admin). 화면은 HashRouter 라 실제 주소는 `/#/admin` 이며,
  `/admin` 으로 들어오면 개발 서버(`frontend/vite.config.ts` 의 `board-admin-redirect`)와 백엔드(`WebConfig.addViewControllers`)가 `/#/admin` 으로 보낸다.
- 관리자 로그인 (`#/admin/login`) : 관리자(`USER_ROLE = ADMIN`)만 로그인할 수 있다. 일반 사용자는 비밀번호가 맞아도 403 `ADMIN_ONLY` 이고 세션을 만들지 않는다.
  - API : `POST /api/auth/v1/admin/login` `{ "userId": "system", "password": "1" }` (검증 순서는 일반 로그인과 같고 마지막에 권한을 본다)
  - 일반 로그인 화면(`#/login`)의 `로그인`과 `회원 가입` 사이에 있는 적색 `관리자 로그인` 버튼으로도 들어온다. (`#/admin` → 관리자 로그인 화면)
  - 로그인 세션은 일반 게시판과 같은 하나(`USER_SESSION`)다. 관리자로 로그인하면 일반 게시판도 그 계정으로 쓰고, 일반 게시판 머리글의 `관리자` 버튼으로 어드민에 들어간다.
  - 로그인하지 않았거나 일반 사용자로 로그인한 상태에서 어드민 주소에 들어오면 관리자 로그인 화면으로 간다. 세션이 만료되면(401) 관리자 로그인 화면으로 간다.
  - 자동 로그인(로그인 상태 유지)으로 들어온 관리자도 관리자 로그인 화면에서 비밀번호를 다시 입력해야 한다. (어드민 API 는 403 `ADMIN_REAUTH_REQUIRED`)
  - `ID 기억하기` 는 일반 로그인과 따로 기억한다. (localStorage `board.rememberedAdminLoginId`)
- 화면 구성 : 머리글 + 왼쪽 메뉴(LNB : 게시글 관리, 사용자 관리) + 오른쪽 내용. 첫 화면은 게시글 관리다. 스마트폰 폭에서는 메뉴가 머리글 아래 가로 탭이 된다.
  - 메뉴를 추가하면 `frontend/src/components/admin/AdminLayout.tsx` 의 `MENUS`, `App.tsx` 의 `/admin` 하위 라우트, `screens.ts` 를 함께 고친다.
- 게시글 관리 (`#/admin/posts`, `pages/admin/AdminPostListPage.tsx`) : 일반 게시판 목록과 같은 목록·검색·정렬·열 너비 조절에
  관리자 기능(엑셀 업로드·양식 다운로드, 엑셀 다운로드, 체크박스 여러 건 삭제)을 더한 화면이다. 일반 게시판 목록(`PostListPage.tsx`)에서는 이 기능을 뺐다.
  - 게시글 상세·글쓰기·글 수정은 일반 게시판과 같은 화면을 어드민 주소(`#/admin/posts/{id}`, `/new`, `/{id}/edit`)로 쓴다. (`frontend/src/utils/area.ts`)
    어드민에서는 다른 사람의 글·댓글도 수정·삭제할 수 있고, 댓글이 달린 글·하위 댓글이 있는 댓글도 삭제할 수 있다.
  - 작성자 이름을 누르면 사용자 관리 상세로 간다.
- 어드민 API `/api/admin/**` 는 관리자만 호출할 수 있다. (`AdminInterceptor`, 로그인 안 됨 401, 일반 사용자 403 `ADMIN_ONLY`)
  게시글 관리의 엑셀·여러 건 삭제 API 는 기존 `/api/board/v1/posts/excel/**`, `/api/board/v1/posts/delete` 를 그대로 쓴다. (서비스에서 403 `ADMIN_ONLY`)

## 사용자 관리 (어드민)
- 목록 (`#/admin/users`) : 아이디, 사용자 이름, 이메일, 권한, 상태, 연속 로그인 실패 횟수, 게시글 수, 마지막 로그인, 가입일
  - 정렬 : 게시글 목록과 같이 헤더를 누르면 그 열 오름차순, 다시 누르면 내림차순(▲/▼ 표시). 기본은 가입일 내림차순이고 같은 값은 아이디 순이다.
    API `sort`(userId|userName|email|userRole|userStatus|loginFailCnt|postCnt|lastLoginAt|createdAt), `order`(asc|desc),
    생략하거나 비우면 `createdAt`, `desc` (`AdminSearchVo.DEFAULT_SORT` / `DEFAULT_ORDER`, SQL 은 `AdminMapper.xml` 의 `sqlOrderBy`)
  - 열 너비 조절 : 게시글 목록과 같이 헤더 경계선을 끌어 바꾸고(더블클릭하면 기본 너비, ←/→ 키도 된다) 브라우저에 기억한다.
    이메일 열이 남는 폭을 맡는다. 저장 키 `board.admin.userList.columnWidths` (`utils/useResizableColumns.ts`, `components/ColumnResizer.tsx`)
  - 검색 조건 패널(목록 위) : 1행 권한·상태(드롭다운), 2행 아이디·이름·이메일(각각 부분 일치) → `검색`. 넣은 조건을 모두 만족하는 사용자를 찾는다.
    `초기화` 는 조건을 모두 비운다. 조건은 주소(쿼리)에 남아 상세에서 돌아와도 유지된다.
  - 페이지당 사용자 수는 15(기본)·30·50·100 중 고른다. API `size` 를 생략하면 15, 최대 100 (`AdminSearchVo.size`)
  - API : `GET /api/admin/v1/users?userId=bear&userName=곰&email=gmail&userRole=USER&userStatus=LOCKED&page=1&size=15`
    (userId·userName·email 부분 일치, userRole `USER|ADMIN`, userStatus `ACTIVE|LOCKED|WITHDRAWN`, 모두 생략 가능)
- 상세 (`#/admin/users/{사용자 ID}`) : 주소 전체, 로그인 실패 횟수, 마지막 로그인, 비밀번호 변경일, 게시글·댓글 수(삭제된 게시글 제외), 최근 수정 일시·수정자
  - API : `GET /api/admin/v1/users/{userId}` (없으면 404 `USER_NOT_FOUND`)
- 권한·상태 변경 : 권한(일반 사용자 / 관리자), 상태(정상 / 잠김 / 탈퇴) → `저장` → 확인 `예`
  - API : `PUT /api/admin/v1/users/{userId}` `{ "userRole": "USER", "userStatus": "WITHDRAWN" }`
  - 정상이 아니던 계정을 정상(`ACTIVE`)으로 바꾸면 로그인 실패 횟수도 0 으로 돌린다.
  - 탈퇴·잠김 계정은 로그인할 수 없다. (403 `ACCOUNT_UNAVAILABLE`)
- 잠금 해제 : 잠긴 사용자에게만 `잠금 해제` 버튼이 보인다. 정상(`ACTIVE`)으로 바꾸고 로그인 실패 횟수를 0 으로 돌린다.
  - API : `POST /api/admin/v1/users/{userId}/unlock` (잠긴 사용자가 아니면 409 `USER_NOT_LOCKED`)
- 사용자 삭제 기능은 두지 않는다. 회원 정보는 작성한 글·댓글의 작성자 정보이기도 하므로 관리자라도 지우지 않고,
  로그인을 막을 때는 상태를 탈퇴(`WITHDRAWN`)로 바꾼다. (탈퇴 계정은 로그인할 수 없다)
- 화면 : 항목은 넓은 화면에서 두 쌍씩(항목명·값 4칸), 좁은 화면에서 한 쌍씩 보여 준다. 권한·상태 변경은 제목·권한·상태·저장을 한 줄에 둔다.
- 본인 계정은 권한·상태를 바꿀 수 없다. (400 `ADMIN_SELF_CHANGE_NOT_ALLOWED`, 관리자가 한 명도 남지 않는 일을 막는다)
- 바뀐 권한·상태는 대상 사용자가 다음에 로그인할 때 반영된다. 이미 로그인한 세션은 로그아웃하거나 세션이 만료될 때까지 이전 권한으로 유지된다.
- 사진 : 상세 맨 위에서 사용자의 사진을 바꾸거나(`사진 바꾸기` → 미리보기 → `사진 저장`) 기본 사진으로 되돌린다. 본인 계정도 된다.
  권한·상태 저장과 따로 바로 저장한다. 규칙은 개인정보 수정의 사진과 같다. (아래 "회원 사진" 절)
  - API : `PUT /api/admin/v1/users/{userId}/photo` (multipart, `photo` 파트), `DELETE /api/admin/v1/users/{userId}/photo` (기본 사진으로)
- 구현 : `com.example.board` (`AdminController`, `AdminService`/`AdminServiceImpl`, `AdminMapper`(`sqlmap/{mysql,postgresql}/board/AdminMapper.xml`),
  `AdminVo`, `AdminSearchVo`, `AdminUpdateVo`) / 화면 `frontend/src/pages/admin/AdminUserListPage.tsx`, `AdminUserDetailPage.tsx`

## 회원 가입 / 회원 정보 / 개인정보 수정
- 로그인 화면의 `로그인`·`관리자 로그인` 버튼 오른쪽 `회원 가입` → 남아 있는 로그인 세션을 먼저 없애고(`POST /api/auth/v1/logout`) 회원 가입 화면(`#/signup`)으로 간다.
- 입력 : 사진(선택), 아이디, 비밀번호, 비밀번호 확인, 사용자 이름, 이메일, 주소 → `가입 완료` → "가입하시겠습니까?" `예`
  - 사진 : `사진 선택` 으로 PNG·JPG(최대 10MB)를 고르면 미리 보여 준다. 고르지 않으면 기본 사진(사람 실루엣)으로 가입한다. (아래 "회원 사진" 절)
  - 아이디 : 영문 소문자로 시작, 영문 소문자/숫자/`.`/`_` 4~20자, 대소문자 구분 없이 유일
  - 비밀번호 : 공백 없이 8~100자, 영문과 숫자를 각각 1자 이상 (`{bcrypt}` 해시로 저장). 비밀번호 확인과 같아야 한다. (다르면 400 `PASSWORD_CONFIRM_MISMATCH`)
  - 사용자 이름 : 2~50자, 유일 (게시글·댓글 작성자로 표시) / 이메일 : 형식 검사, 100자 이하, 유일
  - 오류 : 입력값 400 `INVALID_INPUT`(칸별 `errors[]`), 중복 409 `USER_ID_DUPLICATED` / `USER_NAME_DUPLICATED` / `EMAIL_DUPLICATED`,
    관리자 가입 시도(`userRole: "ADMIN"`) 403 `SIGNUP_ADMIN_NOT_ALLOWED`
  - 주소 : `주소 검색` → 팝업에서 도로명 + 건물번호(예: `세종대로 209`) 또는 동·리 + 지번(예: `세종로 77-6`, `청운동 산 1-1`)으로 검색
    → 목록(우편번호, 도로명주소·참고항목, 지번주소)에서 선택 → 상세 주소 입력(선택). 시도·시군구를 앞에 붙여 좁힐 수 있다(예: `종로구 세종대로 209`).
    화면은 고른 주소의 도로명주소관리번호만 보내고, 서버가 `TB_ZIPCODE` 에서 우편번호·도로명주소를 찾아 저장한다. (없으면 400 `ADDRESS_NOT_FOUND`)
- 가입하면 일반 사용자(`USER_ROLE = USER`), 정상(`USER_STATUS = ACTIVE`) 상태로 등록되어 바로 로그인할 수 있다.
  완료 안내와 함께 로그인 화면으로 돌아가며 가입한 아이디가 채워진다. `CREATED_BY` 는 가입한 본인 `USER_ID` 다.
- 게시글 목록의 작성자 이름을 누르면 회원 정보 화면(`#/users/{사용자 ID}`)에서 사진, 사용자 이름, 이메일, 주소, 권한, 상태, 가입일을 본다.
  - 주소는 본인과 관리자에게만 모두 보여 주고, 다른 사용자에게는 시도·시군구까지만 보여 준다. (우편번호·상세 주소 숨김, `addressMasked`)
  (로그인 ID, 비밀번호, 로그인 이력은 보여 주지 않는다)
- 개인정보 수정 : 머리글의 `OOO님 (아이디)` 를 누르면 개인정보 수정 화면(`#/my-info`)으로 간다. 로그인한 본인의 사진, 이메일, 주소, 비밀번호를 바꾼다.
  - 아이디·사용자 이름은 보여 주기만 하고 바꿀 수 없다. `저장` → "수정하시겠습니까?" `예`
  - 사진 : `사진 바꾸기` → 미리보기 → 아래 `저장` 을 누르면 다른 칸과 함께 올린다. (`PUT /me/photo` 를 먼저 부르고 `PUT /me`, 사진 오류면 다른 칸도 저장하지 않는다)
    사진 칸이 폼 안에 있어 사용자는 아래 `저장` 을 누르므로 따로 `사진 저장` 버튼을 두지 않는다. `기본 사진으로` 는 확인 `예` 를 누르면 바로 되돌린다.
  - 이메일 : 회원 가입과 같은 규칙. 다른 사용자가 쓰는 이메일이면 409 `EMAIL_DUPLICATED` (자기 이메일을 그대로 두면 통과)
  - 주소 : 저장된 주소를 보여 준다. `주소 검색` 으로 새 주소를 고른 경우에만 도로명주소관리번호를 보내 우편번호·기본 주소를 바꾸고,
    고르지 않으면 상세 주소만 바꾼다. (기존 회원의 주소에는 도로명주소관리번호가 저장되어 있지 않다)
  - 비밀번호 : 현재 비밀번호, 새 비밀번호, 새 비밀번호 확인. 새 비밀번호를 비우면 바꾸지 않는다.
    바꿀 때는 회원 가입과 같은 규칙이고 확인과 같아야 하며(400 `PASSWORD_CONFIRM_MISMATCH`),
    현재 비밀번호가 맞아야 한다(400 `CURRENT_PASSWORD_MISMATCH`, 로그인해 둔 PC 나 탈취한 자동 로그인 쿠키로 비밀번호를 바꾸지 못하게 한다).
    바꾸면 `PASSWORD_CHANGED_AT` 을 기록하고 그 사용자의 자동 로그인 토큰(`TB_BOARD_LOGIN_TOKEN`)을 모두 지운다. 지금 로그인 세션은 그대로 쓴다.
  - 저장하면 로그인 세션(`USER_SESSION`)의 이메일도 바꾼다. 수정자(`UPDATED_BY`)는 본인이다.
- API : `POST /api/user/v1/signup` (로그인 불필요, 기존 세션이 있으면 없앤다. JSON, 사진과 함께면 multipart),
  `GET /api/user/v1/users/{userId}` (로그인 필요, 없으면 404 `USER_NOT_FOUND`),
  `PUT /api/user/v1/me` (개인정보 수정, 로그인 필요, 로그인 세션의 본인만 바꾼다), 사진 API 는 아래 "회원 사진" 절
  - 주소 검색 : `GET /api/zipcode/v1/addresses?keyword=세종대로 209&page=1&size=10` (로그인 불필요, 형식이 틀리면 400 `ADDRESS_KEYWORD_INVALID`)
    검색어 해석은 `ZipcodeKeyword`, SQL 은 `sqlmap/{mysql,postgresql}/board/ZipcodeMapper.xml` (도로명 / 대표 지번 / 관련 지번을 UNION, 지번은 `TB_ZIPCODE_LEGAL_DONG` 으로 법정동코드를 찾는다)
    `TB_ZIPCODE` 인덱스는 이 검색이 쓰는 PK·도로명(`IDX_ZIPCODE_ROAD_NM`)·지번(`IDX_ZIPCODE_JIBUN`)만 둔다.
    쓰지 않던 우편번호·도로명코드 인덱스는 `V20261128_01__zipcode_unused_index.sql` 로 지웠다. (`db/migration`, `db/postgresql/migration`)
  - 주소 컬럼 : `db/migration/V20261112_01__user_address.sql` (`ZIPCODE`, `ADDRESS`, `ADDRESS_DETAIL`)
- 구현 : `UserController`, `UserService`/`UserServiceImpl`, `UserMapper`(`sqlmap/{mysql,postgresql}/board/UserMapper.xml`), `UserSignupVo`, `MyInfoUpdateVo`, `UserVo`,
  `ZipcodeController`, `ZipcodeService`/`ZipcodeServiceImpl`, `ZipcodeMapper`, `ZipcodeKeyword`, `ZipcodeVo`
  / 화면 `frontend/src/pages/SignupPage.tsx`, `UserDetailPage.tsx`, `MyInfoPage.tsx`, `frontend/src/components/AddressSearchModal.tsx`

## 회원 사진 (MySQL BLOB CRUD 예제)
- 회원마다 증명 사진 한 장을 `TB_BOARD_USER.PHOTO` 에 파일 내용 그대로 저장한다. 로그인한 사용자는 다른 회원의 사진도 본다.
- 컬럼 형식 `MEDIUMBLOB NOT NULL` : MySQL BLOB 형식별 최대 크기는 `TINYBLOB` 255B, `BLOB` 64KB, `MEDIUMBLOB` 16MB, `LONGBLOB` 4GB 다.
  사진 한도 10MB 가 들어가는 가장 작은 형식을 쓴다. (`BLOB` 은 사진 한 장도 넘치기 쉽고 `LONGBLOB` 은 한도가 쓸데없이 크다)
  사진을 올리지 않으면 기본 사진을 넣으므로 늘 값이 있다. BLOB 은 기본값을 둘 수 없어 애플리케이션이 넣는다.
- 기본 사진 : 사람 실루엣만 그린 300×400 PNG(약 3KB). 서버 `src/main/resources/image/default-photo.png` 와 화면
  `frontend/src/assets/images/default-photo.png` 는 같은 파일이며 `frontend/tools/make_default_photo.py` 로 함께 다시 만든다.
- 규칙 : PNG·JPG(`.png` `.jpg` `.jpeg`)만, 최대 10MB(`board.user.photo.max-size`).
  서버는 크기 → 확장자 → 파일 앞부분 시그니처(PNG `89 50 4E 47 …`, JPEG `FF D8 FF`) → ImageIO 로 가로·세로를 읽을 수 있는지 순서로 검사한다.
  (확장자·Content-Type 은 바꿔 보낼 수 있으므로 내용까지 본다) 형식 오류 400 `PHOTO_INVALID_TYPE`, 크기 초과 413 `PHOTO_SIZE_EXCEEDED`.
  multipart 파일 한도(`board.file.max-size`)를 넘으면 그보다 먼저 413 `FILE_SIZE_EXCEEDED` 가 된다.
  화면도 고를 때 확장자·크기를 먼저 검사한다. (`utils/photo.ts`, `MAX_PHOTO_BYTES` ↔ `board.user.photo.max-size`)
- 사진은 줄이거나 자르지 않고 그대로 저장한다. 화면이 3:4 상자에 꽉 차게(`object-fit: cover`) 보여 준다. (`components/UserPhoto.tsx`)
- CRUD
  | 작업 | API | SQL (`UserMapper.xml`) |
  |---|---|---|
  | 등록 | `POST /api/user/v1/signup` multipart (가입 항목은 폼 필드, `photo` 파트 선택) | `insertUser` 의 `PHOTO = #{photo}` |
  | 조회 | `GET /api/user/v1/users/{userId}/photo` → `image/png` / `image/jpeg` | `selectPhoto` (`resultType="_byte[]"`, 매퍼 반환형 `Optional<byte[]>`) |
  | 수정 | `PUT /api/user/v1/me/photo` multipart `photo`, 어드민 `PUT /api/admin/v1/users/{userId}/photo` | `updatePhoto` |
  | 삭제 | `DELETE /api/user/v1/me/photo`, 어드민 `DELETE /api/admin/v1/users/{userId}/photo` → 기본 사진으로 되돌린다 | `updatePhoto` (기본 사진) |
  - 사용자 행은 지우지 않으므로(어드민 사용자 관리에 삭제 없음) 사진 "삭제" 는 NULL 이 아니라 기본 사진으로 되돌리는 것이다.
- MyBatis : `byte[]` 필드·파라미터는 `jdbcType` 을 적지 않으면 `ByteArrayTypeHandler`(`setBytes` / `getBytes`)로 BLOB 과 주고받는다.
  P6Spy 는 `excludebinary=true` 라 SQL 로그에 사진 내용을 찍지 않는다.
- 성능 : 사진은 회원 정보·목록 조회에서 읽지 않고 사진 조회에서만 읽는다. (`selectUser`, 어드민 `userColumns` 에 `PHOTO` 없음)
  회원 정보에는 사진 버전 `photoVersion`(= `UNIX_TIMESTAMP(COALESCE(UPDATED_AT, CREATED_AT))`)만 담는다. 화면은
  `<img src=".../photo?v={photoVersion}">` 로 받고 서버는 `Cache-Control: max-age=86400, private` 로 캐시하게 한다.
  사진이 바뀌면 버전이 바뀌어 주소가 달라지므로 새로 받는다. (같은 화면에서 잇달아 바꾸면 화면이 센 번호를 더 붙인다)
  한 번에 보내는 크기가 MySQL `max_allowed_packet`(8.0 기본 64MB)보다 크면 안 되므로 한도를 그 아래로 둔다.
- DB : `db/schema/tb_board_user.sql`, 기존 DB 는 `db/migration/V20261126_01__user_photo.sql` (컬럼 추가 → 기존 사용자에게 기본 사진 → NOT NULL)
- 구현 : `UserPhotoSupport`(기본 사진, 검증, Content-Type), `BoardUserPhotoProperties`, `UserController`/`UserService`, `AdminController`/`AdminService`
  / 화면 `components/UserPhoto.tsx`, `PhotoInput.tsx`, `UserPhotoEditor.tsx`, `utils/photo.ts`

## 요청 추적 ID (Trace ID, MDC)
- 요청이 들어온 시점부터 응답할 때까지 같은 요청의 모든 로그(보안 필터, 컨트롤러, 서비스, SQL)에 같은 ID 가 찍힌다. 예: `[703a405e-...] INFO ...`
- 요청 헤더 `X-Correlation-Id` 가 있으면(영문/숫자/`._-` 64자 이내) 그 값을, 없으면 UUID 를 쓴다. 응답 헤더 `X-Correlation-Id` 로 돌려준다.
- 구현: `com.example.base.filter.TraceIdFilter` (가장 먼저 실행되는 서블릿 필터), MDC 키 `traceId`, 로그 패턴 `logback-spring.xml`
- 요청 밖의 로그(기동, 스케줄러 등)는 `[-]` 로 찍힌다. `@Async` 등 다른 스레드에는 자동으로 전달되지 않는다.
- API 요청/응답 로그(`HttpInterceptor`): `[API Request] >>>>>` / `[API Response] <<<<` 블록에 화면 ID(요청 헤더 `X-Screen-Id`, 있을 때만), 사용자 ID, 요청 IP, 응답 상태, 소요 시간을 남긴다. 오류 응답도 남으며 Swagger 경로는 제외한다.
  - 화면 ID 는 프론트엔드가 현재 화면 경로로 정해 모든 API 요청에 자동으로 붙인다 (`frontend/src/screens.ts`):
    `LOGIN`, `USER-SIGNUP`, `USER-DETAIL`, `USER-MY-INFO`, `BOARD-LIST`, `BOARD-POST-NEW`, `BOARD-POST-EDIT`, `BOARD-POST-REPLY`, `BOARD-POST-SECRET`, `BOARD-DETAIL`,
    어드민 `ADMIN-LOGIN`, `ADMIN-HOME`, `ADMIN-POST-LIST`, `ADMIN-POST-NEW`, `ADMIN-POST-EDIT`, `ADMIN-POST-REPLY`, `ADMIN-POST-SECRET`, `ADMIN-POST-DETAIL`, `ADMIN-USER-LIST`, `ADMIN-USER-DETAIL`.
    화면을 추가하면 이 목록에도 추가한다.

## 로딩 표시 (API 요청 중)
- 화면에서 백엔드 REST API 를 호출하는 동안 화면 가운데에 원형 점 애니메이션(Windows 부팅 화면 스타일 GIF)을 보여 준다. 일반 게시판·어드민 공통이다.
  - 0.3초 안에 끝나는 요청에는 보이지 않고(빠른 응답마다 깜빡이지 않도록), 한 번 보이면 0.4초는 유지한다.
  - 여러 요청이 겹치면 모두 끝날 때 사라진다. 표시 중에는 화면을 반투명하게 덮어 같은 버튼을 다시 누를 수 없다.
- 구현 : `frontend/src/api/client.ts` 의 axios 인터셉터가 요청 수를 세고(`api/loading.ts`), `components/GlobalLoading.tsx` 가 보여 준다.
  - 띄우지 않을 요청은 axios 설정에 `showLoading: false` 를 준다. (엑셀 업로드는 자체 진행률 창이 있어 띄우지 않는다)
- 이미지 : `frontend/src/assets/images/loading.gif` (96px, 흰 배경, 60프레임 1.8초 반복, 사이트 강조색 그라데이션)
  - `frontend/tools/make_loading_gif.py` 로 만든다. 크기·색·속도를 바꾸려면 스크립트 상단 값을 고쳐 `python tools/make_loading_gif.py` (frontend 폴더, Pillow 필요)

## 붙박이글 (공지 고정)
- 붙박이글은 관리자만 등록·지정한다. 어드민 게시글 관리의 글쓰기·글 수정 화면에서 `붙박이글로 등록` 을 체크하면 목록의 모든 페이지 맨 위에 고정된다. (번호 칸에 `공지` 표시)
  - 일반 게시판의 글쓰기·글 수정 화면에는 `붙박이글로 등록` 칸이 없다. (관리자도 같다. 수정은 붙박이글 여부를 보내지 않으므로 그대로 둔다)
  - 서버도 관리자가 아니면 `pinned: true` 를 403 `ADMIN_ONLY` 로 막는다. 답글은 관리자라도 붙박이글이 될 수 없다(400 `REPLY_PINNED_NOT_ALLOWED`).
  - 붙박이글에는 답글을 달 수 없고(400 `REPLY_TO_PINNED_NOT_ALLOWED`), 답글이 달린 글은 붙박이글로 바꿀 수 없다(409 `PINNED_POST_HAS_REPLIES`).
- 어드민 게시글 관리의 `글쓰기`(`#/admin/posts/new`)는 공지 등록 화면이다. `붙박이글로 등록` 이 체크된 채 풀 수 없고,
  제목은 `[공지] ` 로 채워져 있다(머리말만 두면 제목이 없는 것으로 본다). 어드민의 글 수정은 일반 글 수정과 같다. (`PostFormPage.tsx`)
- 최대 5개 (`BoardServiceImpl.MAX_PINNED_POSTS`, 프론트엔드 `MAX_PINNED_POSTS`). 초과하면 409 `PINNED_LIMIT_EXCEEDED`
  - 건수 확인은 `SELECT ... FOR UPDATE` 로 잠가 동시에 등록해도 5개를 넘지 않는다.
- 컬럼 `TB_BOARD_POST.PINNED_YN` (마이그레이션 `db/migration/V20261110_01__pinned_post.sql`, 기존 `[공지]` 글 3건 전환 포함)
- API: `GET /api/board/v1/posts/pinned`. 등록/수정 요청의 `pinned`(true/false), 수정 시 생략하면 그대로 둔다.
- 붙박이글은 일반 목록과 전체 글 수에서 빠지며 검색·정렬과 무관하게 항상 위에 작성일 내림차순(최신 글 먼저)으로 보인다.

## 비밀글
- 작성자가 비밀번호(숫자 네 자리, 영문자·특수문자 불가)를 걸어 다른 사용자가 내용을 보지 못하게 한 글이다. 답글도 비밀글로 쓸 수 있다.
- 쓰기 : 글쓰기·답글 쓰기·글 수정 화면 하단의 `비밀글로 등록` 을 고르면 바로 오른쪽에 비밀번호 칸이 나온다.
  안내 문구 "비밀번호는 네 자리 숫자로만 입력 가능합니다." (칸에는 숫자만 입력되고 네 자리까지)
  - 비밀글 수정에서 비밀번호를 비워 두면 기존 비밀번호를 쓰고, 입력하면 바꾼다. 체크를 풀면 일반 글이 되고 비밀번호는 지워진다.
- 목록 : 제목 앞에 자물쇠 아이콘(`assets/images/lock.svg`, 노랑 + 검정)이 붙는다. 제목은 누구에게나 보인다.
- 보기 : 작성자 본인과 관리자는 비밀번호 없이 본다. 답글이면 원글 작성자도 비밀번호 없이 본다. (문의 글에 관리자가 비밀 답글을 달면 문의한 사람이 본다)
  - 그 밖의 사용자가 열면 비밀번호 입력 화면(`#/posts/{ID}/secret`)으로 간다. 맞히면 상세로 가고, 맞히지 못하면 볼 수 없으며 `이전 화면` 으로 목록에 돌아간다.
  - 맞힌 글은 그 로그인 세션 동안 다시 묻지 않는다. (HttpSession `UNLOCKED_SECRET_POSTS`, 로그아웃·다시 로그인·세션 만료 때 사라진다)
  - 관리자 판단은 다른 관리자 기능과 같다. 자동 로그인 세션의 관리자는 비밀번호를 넣어야 한다.
  - 볼 수 없는 비밀글은 상세(조회수도 올리지 않는다)·댓글·첨부 파일 다운로드가 403 `SECRET_POST_LOCKED` 다.
  - 내용 검색(제목+내용, 내용)은 비밀글 본문을 작성자와 관리자에게만 검색한다. 검색 결과로 남의 비밀글 내용을 짐작하지 못하게 한다. (`sqlContentSearchable`)
- API : 등록·수정 요청의 `secret`(true/false), `secretPassword`(숫자 네 자리, 응답에는 넣지 않는다)
  - 비밀번호 없이 비밀글로 등록·변경 400 `SECRET_PASSWORD_REQUIRED`, 형식 오류 400 `INVALID_INPUT`(`valid.secret.password`)
  - 비밀번호 확인 `POST /api/board/v1/posts/{postId}/secret/verify` `{ "password": "1234" }` → 200, 틀리면 403 `SECRET_PASSWORD_MISMATCH`
- DB : `TB_BOARD_POST.SECRET_YN`, `SECRET_PASSWORD` (bcrypt 해시. 네 자리 숫자는 경우의 수가 1만 개뿐이라 DB 가 유출되어도 바로 풀리지 않도록 느린 해시를 쓴다)
  기존 DB 는 `db/migration/V20261126_03__secret_post.sql`
  - 비밀번호를 여러 번 틀려도 막지 않는다. 네 자리 숫자는 하나씩 넣어 보면 풀 수 있으므로 내용을 확실히 지켜야 하는 글에는 맞지 않는다.
- 구현 : `BoardServiceImpl` (`canReadWithoutPassword`, `prepareSecretPassword`, `verifySecretPassword`), `SessionUtils.unlockSecretPost`,
  화면 `PostFormPage`(비밀글 칸), `SecretPostPage`(비밀번호 입력), `PostDetailPage`(403 이면 비밀번호 화면으로)

## 답글 (답변 게시글)
- 답글은 어떤 게시글에 답하는 별도의 게시글이다. 댓글(게시글 아래에 여러 사람이 의견을 다는 것)과 다르다.
  - 한 단계뿐이다. 답글에는 답글을 달 수 없다(400 `REPLY_TO_REPLY_NOT_ALLOWED`). 답글에 대한 의견은 그 답글의 댓글로 단다.
  - 답글은 붙박이글이 될 수 없다(400 `REPLY_PINNED_NOT_ALLOWED`). 첨부 파일은 일반 게시글처럼 등록할 때 올릴 수 있다.
  - 붙박이글(공지)에는 일반 사용자도 관리자도 답글을 달 수 없다(400 `REPLY_TO_PINNED_NOT_ALLOWED`).
    그래서 답글이 달린 글은 붙박이글로 바꿀 수 없다(409 `PINNED_POST_HAS_REPLIES`). 붙박이글에는 늘 답글이 없다.
- 쓰기 : 답글도 붙박이글도 아닌 게시글 상세 아래의 `답변하기` → 답글 쓰기 화면(`#/posts/{원글 ID}/reply`)
  - 제목은 `[Re] 원글 제목` 으로 채워져 있고 바꿀 수 있다. (머리말만 두면 제목이 없는 것으로 본다)
  - 어드민 게시글 관리 상세에도 `답변하기` 가 있다. (`#/admin/posts/{원글 ID}/reply`, 건의·문의 글에 관리자가 바로 답한다)
  - 답글 상세의 제목 위에 `↳ 원글 제목 의 답글` 링크가 있다. (원글이 삭제되었으면 "삭제된 게시글의 답글")
- 목록 : 답글은 원글 바로 아래에 번호 없이, 제목을 들여 쓰고 앞에 꺾쇠 아이콘(`assets/images/reply.svg`)을 붙여 보여 준다. (원글 안에서 등록 순)
  - 페이지는 원글과 답글을 합한 행 수로 자른다. 페이지당 15건(30·50·100)이면 원글 + 답글이 정확히 그 수다. `총 N건` 도 원글 + 답글이다.
  - 그래서 원글과 답글이 페이지 경계에서 나뉠 수 있다. 원글이 앞 페이지에 있는 답글은 제목 뒤에 "앞 페이지 글의 답글" 을 붙인다.
  - 번호는 원글에만 붙는다. (검색 결과 안의 원글 등록 순번) 정렬을 바꿔도 답글은 원글 바로 아래에 있다.
  - SQL : `selectPosts` 가 원글(`ROOT`)과 답글을 한 줄씩 펼친 행(`LIST`)을 원글 정렬 순서(`GROUP_SEQ`) → 답글 등록 순으로 늘어놓고 `LIMIT/OFFSET` 으로 자른다.
  - 검색은 원글이나 그 답글 중 하나라도 맞으면 그 원글을 찾고, 원글 아래에 답글을 모두 보여 준다.
  - 엑셀 다운로드도 원글 바로 아래에 답글 행(번호 없음)을 둔다.
- 삭제 : 일반 사용자는 답글이 달린 원글을 지울 수 없다(409 `POST_HAS_REPLY_POSTS`). 관리자가 원글을 지우면(여러 건 삭제 포함) 답글도 함께 논리 삭제한다.
- API : `POST /api/board/v1/posts` 에 `parentPostId`(원글 ID)를 넣는다. (JSON, multipart 폼 필드 모두) 원글이 없으면 404 `POST_NOT_FOUND`
  - 목록 응답은 답글을 행으로 펼친다. (`parentPostId` 가 있는 행) 붙박이글 응답은 붙박이글마다 `replies`(답글 목록)
  - 상세 응답에 `parentPostId`, `parentTitle`(답글이면 원글 제목), `replyCnt`(원글이면 답글 수)
  - 수정으로는 원글을 바꿀 수 없다. (보내도 무시한다)
- DB : `TB_BOARD_POST.PARENT_POST_ID` (원글 POST_ID, 일반 게시글은 NULL, `IDX_POST_PARENT`, FK `FK_POST_PARENT`),
  기존 DB 는 `db/migration/V20261126_02__reply_post.sql`
- 구현 : `BoardMapper.xml` (`sqlSearchConditions`, `selectReplyPosts`, `selectReplyPostsForExcel`, `softDeleteReplyPosts`),
  `BoardServiceImpl` (`attachReplies`, `checkReplyParent`, `checkPinned`), 화면 `PostListPage` / `AdminPostListPage` 의 `renderRow`·`pageRows`, `PostFormPage`(답글 쓰기), `PostDetailPage`(`답변하기`)

## 목록 정렬
- 기본 정렬은 작성일 내림차순(최신 글 먼저). 헤더(번호·제목·작성자·작성일·조회)를 누르면 그 열 오름차순, 다시 누르면 내림차순이다.
- API `sort`(no|title|writer|createdAt|viewCnt), `order`(asc|desc) 를 생략하거나 비우면 `createdAt`, `desc` (`BoardSearchVo.DEFAULT_SORT` / `DEFAULT_ORDER`)
- 값이 같은 글끼리는 POST_ID 를 같은 방향으로 정렬해 순서를 고정한다. 번호는 정렬과 관계없이 등록 순번이다.
- 목록 표 바로 위 한 줄에 왼쪽 `총 N건`, 오른쪽 버튼(글쓰기, 어드민은 엑셀·삭제)을 둔다. 사용자 관리도 같다. (`components/ListToolbar.tsx`)
- 페이지당 게시글 수는 목록 오른쪽 아래에서 15(기본)·30·50·100 중 고른다. API `size` 를 생략하면 15, 최대 100 (`BoardSearchVo.size`)
- 제목 뒤 표시 (일반·어드민 목록, 붙박이글 포함, `components/PostTitleBadges.tsx`)
  - 댓글이 있으면 `[댓글 수]`, 첨부 파일이 있으면 한 칸 띄우고 45도 기울인 클립 아이콘(`assets/images/clip.svg`)을 붙인다.
  - 목록 API 의 `hasFile` 로 판단한다. 파일 목록은 내려주지 않고 `EXISTS (SELECT 1 FROM TB_BOARD_FILE ...)` 로 있는지만 본다. (`BoardMapper.xml` 의 `sqlPostColumns`)

## 엑셀 다운로드
- 어드민 게시글 관리 화면(`#/admin/posts`)의 `엑셀 다운로드` (관리자 전용, 일반 게시판 목록에는 없다. 서버도 관리자가 아니면 403 `ADMIN_ONLY`) : 현재 검색 조건·정렬에 맞는 전체 글(페이지 무관, 붙박이글이 맨 위)을 `게시글_엑셀_다운로드_yyyyMMdd.xlsx` 로 받는다.
  - API: `GET /api/board/v1/posts/excel` (목록과 같은 searchType/keyword/sort/order)
  - 최대 행 수 `board.excel.max-rows` (기본 100,000). 초과하면 파일을 만들지 않고 400 `EXCEL_ROW_LIMIT_EXCEEDED`
- 구현: `com.example.base.utils.ExcelUtils` + `@ExcelColumn` (`com.example.base.annotation`) (라이브러리 `org.dhatim:fastexcel`, Apache POI 미사용)
  - VO 필드(또는 인자 없는 getter)에 `@ExcelColumn(header = "제목", order = 3, width = 60)` 을 붙이면 그 열만 내려간다.
  - 상위 클래스 필드(`BaseVo.createdAt` 등)는 하위 VO 에서 getter 를 재정의해 붙인다. (`BoardPostVo.getCreatedAt`)
  - 서식은 헤더 배경색·굵게, 테두리, 날짜 형식, 헤더 틀 고정·자동 필터만 넣는다. Boolean 은 Y/N 으로 쓴다.
- 한글: xlsx 내부는 UTF-8 XML 이라 내용은 깨지지 않는다. 파일명은 `Content-Disposition: filename*=UTF-8''…` (RFC 6266)
- 의존성을 추가·변경하면 IntelliJ 에서 Gradle 프로젝트를 다시 불러와야(Reload All Gradle Projects) IDE 실행에 반영된다.

## 게시글 삭제 (논리 삭제)
- 게시글 삭제는 행을 지우지 않고 `TB_BOARD_POST.DELETED_YN` 을 `N` → `Y` 로 바꾼다. 삭제 시각·삭제한 사용자는 `UPDATED_AT` / `UPDATED_BY` 에 남는다.
  - 마이그레이션 `db/migration/V20261111_01__post_soft_delete.sql` (컬럼 위치: `PINNED_YN` 다음, 백업 `db/backup/board_db_20261111_before_post_soft_delete.sql`)
  - 목록·건수·붙박이글(최대 5개 계산 포함)·상세·엑셀 다운로드·댓글·첨부 파일 다운로드는 모두 `DELETED_YN = 'N'` 인 글만 본다. 삭제된 글은 404 `POST_NOT_FOUND`
  - 삭제된 글의 댓글과 첨부 파일(정보·물리 파일)은 그대로 남는다. 되살리려면 `DELETED_YN = 'N'` 으로 바꾸면 된다. 댓글 삭제는 지금처럼 실제 삭제다.
- 관리자 일괄 삭제: 어드민 게시글 관리 목록의 번호 왼쪽 체크박스(헤더 체크박스 = 화면의 붙박이글 + 현재 페이지 글 모두 선택) → 글쓰기 오른쪽 `삭제`
  - 선택한 글이 없으면 "삭제할 게시글을 선택해 주세요.", 있으면 "N건의 게시글을 삭제하시겠습니까?" `예` → 삭제 후 결과 안내, 목록 새로 고침
  - 체크박스와 `삭제` 버튼은 어드민 게시글 관리에만 있다. 서버도 관리자가 아니면 403 `ADMIN_ONLY`. 댓글이 달린 글도 삭제하며, 원글의 답글도 함께 삭제한다.
  - 헤더 체크박스는 화면에 보이는 답글도 함께 고른다.
  - API: `POST /api/board/v1/posts/delete` `{ "postIds": [1, 2, 3] }` (최대 1,000건) → `{ "requested": 3, "deleted": 3 }`
    그사이 다른 사람이 지운 글은 건너뛰므로 `deleted` 가 `requested` 보다 작을 수 있다.

## 엑셀 업로드 (게시글 일괄 등록, 관리자 전용)
- 어드민 게시글 관리 화면(`#/admin/posts`)의 `양식 다운로드` 링크와 `엑셀 업로드` 버튼 (일반 게시판 목록에는 없다). 서버도 관리자가 아니면 403 `ADMIN_ONLY`
- 사용 순서: `양식 다운로드` → 양식(제목, 내용, 공지)의 2행부터 게시글 입력 → `엑셀 업로드` → 파일 선택 → "해당 엑셀 파일을 업로드하여 일괄 등록하시겠습니까?" `예`
  - 작성자는 업로드한 관리자, 공지는 `Y`(붙박이글) / `N` 또는 빈칸(일반 글). 댓글·첨부 파일은 대상이 아니다.
  - 양식 헤더 셀에 입력 안내 메모가 있다. 업로드는 헤더 이름으로 열을 찾으므로 열 순서는 바꿔도 되고 헤더 이름은 바꾸면 안 된다.
- 검증 (하나라도 실패하면 아무것도 등록하지 않는다, 400)
  - `EXCEL_INVALID_FILE` : `.xlsx` 가 아니거나 읽을 수 없는 파일 (구형 `.xls`, 암호 설정, 손상)
  - `EXCEL_INVALID_HEADER` : 첫 행에 양식의 열(제목, 내용, 공지)이 없음
  - `EXCEL_NO_DATA` : 데이터 행 없음 (빈 행은 건너뛴다)
  - `EXCEL_UPLOAD_ROW_LIMIT_EXCEEDED` : 최대 건수 `board.excel.upload.max-rows` (기본 100) 초과
  - `EXCEL_VALIDATION_FAILED` : 값 오류. 모든 행의 오류를 `errors[]` 의 `{ row: 엑셀 행 번호, field: 열 이름, message }` 로 한 번에 알려 주며, 화면은 행·항목·오류 내용 표로 보여 준다.
    (제목 필수·200자 이하, 내용 필수·10,000자 이하, 공지 Y/N, 붙박이글이 최대 5개를 넘는 행)
- 등록: 검증을 통과한 행을 MyBatis Batch(`ExecutorType.BATCH`)로 한 트랜잭션에 INSERT 한다. 도중에 실패하면 모두 롤백된다.
  - `board.excel.upload.batch-size` (기본 10) 건씩 DB 로 보내며, MySQL 드라이버 `rewriteBatchedStatements=true` (`spring.datasource.hikari.data-source-properties`)로 다건 INSERT 한 문장이 된다.
    (예: 100건 → INSERT 10문장)
- 진행 상황: 검증을 통과하면 응답이 200 `application/x-ndjson` 으로 바뀌어 DB 로 보낼 때마다 한 줄씩 온다. 화면은 진행 막대와 `총 N개 중 M개 처리 중 (P% 완료)` 를 보여 준다.
  ```
  {"type":"progress","processed":10,"total":100,"percent":10}
  {"type":"done","processed":100,"total":100,"percent":100}     (등록 도중 오류는 {"type":"error","code":...,"message":...})
  ```
  - 같은 요청 스레드에서 응답을 바로 쓰므로(`NdjsonProgressStream`) 로그인 세션·트랜잭션·Trace ID 가 그대로 유지되고, 별도 작업 ID·폴링 API 가 필요 없다.
  - 100건은 1초 안에 끝나므로 진행 막대가 금방 찬다. batch-size 를 줄이면 더 잘게 갱신된다.
- API: `GET /api/board/v1/posts/excel/template` (양식), `POST /api/board/v1/posts/excel/upload` (multipart `file`)
- 구현: `ExcelUtils.read` / `ExcelUtils.template` (+ `@ExcelColumn(comment)`), 업로드 VO `BoardPostExcelVo`, `MyBatisBatchExecutor`, `NdjsonProgressStream`
  (읽기 라이브러리 `org.dhatim:fastexcel-reader`), 화면 `frontend/src/components/ExcelUpload.tsx`
- 테스트용 엑셀 파일: `src/test/resources/excel/upload/` (정상·오류 사례별 파일과 예상 결과는 그 폴더의 `README.md`)

## 첨부 파일
- 게시글 등록 시에만 첨부 가능 (댓글 불가). 테이블 DDL: `db/schema/tb_board_file.sql`
- 저장 위치: `{board.file.upload-dir}/yyyy/MM/dd/{UNIX Epoch 초}.{원본 확장자}` (같은 초 충돌 시 `_1`, `_2` …)
- 설정 (`application.yml`)
  - `board.file.upload-dir` : 프로파일별 저장 루트 (local/dev 는 `${user.home}/board/uploads`, 환경변수 `BOARD_UPLOAD_DIR` 로 변경 가능)
  - `board.file.max-size` : 파일 1개당 최대 크기 (기본 10MB, 초과 시 413 `FILE_SIZE_EXCEEDED`)

## 다국어 메시지
- 메시지 파일: `src/main/resources/message/messages.properties` (기본, 한국어), `messages_en/_de/_fr/_zh/_ja.properties`
  - 오류 응답 `message` 는 `error.{ErrorCode 이름}` 키, 입력값 검증 메시지는 `jakarta.validation.constraints.*.message` / `valid.*` 키
- 언어 결정: 요청의 `Accept-Language` 헤더 (브라우저 언어를 그대로 따른다)
  - 지원 언어(`board.web.supported-locales`) 중 우선순위가 가장 높은 언어, 없으면 `spring.web.locale`(ko)
  - 서버 전체를 한 언어로 고정: `spring.web.locale-resolver=fixed` + `spring.web.locale=en` (환경변수 `SPRING_WEB_LOCALE_RESOLVER`, `SPRING_WEB_LOCALE`)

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
