# 운영 구성

프로파일별 운영 구성과 MySQL / PostgreSQL 이중 DB 설정을 설명한다.

## 프로파일별 운영 구성
이 프로젝트는 개발 표준·예제 코드를 보여 주는 샘플이다. 프로파일은 다음과 같이 운영한다. (`application.yml`, 기본 `local`)

| | local | dev | prod |
|---|---|---|---|
| 용도 | 개발자 PC. `D:\ZIPDEV` 압축 개발 환경(IntelliJ, MySQL 바이너리·테스트 데이터 포함)을 풀어 바로 실행 | 개발 서버 (CentOS 등) | 운영 서버 |
| 실행 | IntelliJ `BoardApplication` + `frontend-start.bat`(Vite 9090) | `java -jar board-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev` | `java -jar board-0.0.1-SNAPSHOT.jar --spring.profiles.active=prod` (Nginx 뒤) |
| 접속 주소 | `http://localhost:9090` | `http://{서버 IP}:8080` (예: `http://192.168.0.24:8080`) | `https://board.architeer.pe.kr` |
| DB | ZIPDEV 의 로컬 MySQL (`-Dusedb=postgresql` 이면 로컬 PostgreSQL) | 외부 MySQL 서버 (또는 PostgreSQL) | 외부 MySQL 서버 (또는 PostgreSQL) |
| DB 접속 정보 | 평문 (ZIPDEV 로컬 전용 샘플 계정) | Jasypt `ENC(...)` (`JASYPT_ENCRYPTOR_PASSWORD`) | Jasypt `ENC(...)` (`JASYPT_ENCRYPTOR_PASSWORD`) |
| 화면과 API | 다른 출처(9090 → 8080), CORS 허용(`board.cors.allowed-origins`) | 같은 출처(jar 가 화면까지 제공) | 같은 출처(Nginx → jar) |
| 쿠키 Secure | 붙이지 않음 (HTTP) | 붙이지 않음 (HTTP) | 붙임 (HTTPS) |

- Vite 개발 서버(9090)는 local 에서만 쓴다. dev/prod 는 `gradle build` 로 만든 jar 하나가 8080 에서 화면(React 빌드 결과)과 API 를 함께 제공하므로 따로 띄우지 않는다.
- 쿠키 Secure : HTTP 로 접속하는 local(localhost)·dev(IP) 에 Secure 쿠키를 내려 주면 브라우저가 저장하지 않는다. (localhost 는 예외로 허용되지만 IP 는 아니다)
  - 세션 쿠키(JSESSIONID)는 prod 만 `server.servlet.session.cookie.secure: true` 다.
  - 자동 로그인 쿠키(`BOARD_REMEMBER_ME`)는 요청이 HTTPS 일 때만 Secure 를 붙이므로 프로파일 설정이 없다. ([기능 명세](features.md) "자동 로그인" 절)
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
  - Jasypt 키는 환경변수로만 받는다. (`JasyptConfig`) `-Djasypt.encryptor.password=...`(VM options), `--jasypt.encryptor.password=...`(프로그램 인자),
    `application.yml` 에 키가 있으면 기동하지 않는다. 명령줄 값은 `ps -ef`·작업 관리자·기동 스크립트에 평문으로 남기 때문이다.
    dev·prod 서버는 서비스 계정의 환경변수(systemd 는 `EnvironmentFile=` 로 권한 600 파일)로 준다.
- 이 값으로 정해지는 것
  - 매퍼 XML : `MyBatisConfig` 가 `classpath:sqlmap/{board.database.type}/**/*.xml` 만 읽는다. → `sqlmap/mysql/` 또는 `sqlmap/postgresql/`
    매퍼 XML 이 하나도 없으면 기동하지 않는다.
  - 접속 정보 : local/dev 는 `board.datasource.{mysql|postgresql}.url/username/password` 중 사용 DB 의 것을 `spring.datasource` 가 가져다 쓴다.
    prod 도 같은 방식이다. (Jasypt `ENC(...)`, 드라이버는 URL 로 정해지므로 `driver-class-name` 을 적지 않는다)
    JDBC 드라이버는 URL 로 고른다. (`driver-class-name` 을 두지 않는다. local/dev 는 P6Spy 가 `jdbc:p6spy:` 뒤의 URL 로 실제 드라이버를 고른다)
  - SQL 로그 : local/dev 는 P6Spy 가 파라미터를 바인딩한 SQL 을 로그에 남긴다. (`board.sql-log.enabled: true`)
    `false` (또는 환경변수 `BOARD_SQL_LOG_ENABLED=false`) 로 바꾸면 찍지 않는다. (`SqlLogConfig`)
    prod 는 `false` 이고, P6Spy 드라이버를 쓰지 않으며 `SqlLogConfig` 도 등록하지 않는다. (`@Profile("!prod")`)
- 매퍼 인터페이스(Java)는 하나다. 같은 namespace·id 의 SQL 을 `sqlmap/mysql/{base,board}/*.xml` 과 `sqlmap/postgresql/{base,board}/*.xml` 에 따로 둔다.
  SQL 을 고치면 두 폴더를 함께 고친다. (MyBatis `databaseId` 로 한 파일에 섞지 않은 이유 : DB 별 SQL 을 파일 단위로 비교·검토하기 쉽고, 한쪽만 고친 것이 눈에 띈다)
- PostgreSQL 접속 정보 (local/dev) : URL 은 `application.yml` 에 있고, 사용자·비밀번호는 환경변수 `BOARD_PG_USERNAME`(기본 `board`) / `BOARD_PG_PASSWORD` 로 준다.
  평문 비밀번호를 커밋하지 않는다. 정해지면 MySQL 처럼 Jasypt `ENC(...)` 로 바꾼다.

### PostgreSQL 설치
1. 데이터베이스와 사용자를 만든다. (psql, 관리자 계정)

       CREATE USER board WITH PASSWORD '비밀번호';
       CREATE DATABASE board_db OWNER board ENCODING 'UTF8' TEMPLATE template0;

2. `board_db` 에 `board` 로 접속해 PostgreSQL DDL 을 FK 순서대로 실행한다.
   `tb_board_user.sql` → `tb_board_post.sql` → `tb_board_comment.sql` → `tb_board_file.sql` → `tb_board_login_token.sql` →
   `tb_zipcode.sql` → `tb_zipcode_jibun.sql` → `tb_zipcode_legal_dong.sql`
   - `tb_board_user.sql` 이 `CREATE EXTENSION IF NOT EXISTS CITEXT` 를 실행한다. 확장을 만들 권한이 없으면 관리자 계정으로 먼저 실행한다.
3. 데이터는 MySQL 에서 옮긴다. (예정) IDENTITY 컬럼은 ID 를 그대로 넣은 뒤 시퀀스를 최대값으로 맞춘다. (`tb_board_post.sql` 주석)

### 도로명주소 데이터 (서울·경기만 둔다)
`TB_ZIPCODE`, `TB_ZIPCODE_JIBUN`, `TB_ZIPCODE_LEGAL_DONG` 은 주소 DB 202610 전체분에서 서울특별시·경기도만 남기고 나머지 시도는 지웠다. (테이블이 너무 커서)
MySQL·PostgreSQL 모두 같다.

| 테이블 | 전체분 | 서울·경기 |
|---|---|---|
| `TB_ZIPCODE` | 6,427,363 | 1,557,189 (서울 522,819 / 경기 1,034,370) |
| `TB_ZIPCODE_JIBUN` | 1,771,727 | 370,731 |
| `TB_ZIPCODE_LEGAL_DONG` | 18,716 | 2,436 |

- 남기는 기준
  - `TB_ZIPCODE` : `SIDO_NM` 이 서울특별시·경기도인 행. 도로명주소관리번호 앞 2자리(시도코드)가 `11`(서울)·`41`(경기)인 행과 같다.
  - `TB_ZIPCODE_JIBUN` : 도로명주소관리번호가 `11`·`41` 로 시작하고 지번의 `SIDO_NM` 도 서울·경기인 행.
    시도 경계의 건물은 도로명주소와 지번의 시도가 다를 수 있다. 도로명주소가 지워진 지번(예: 인천 건물의 경기 지번)이 남으면
    지번 검색의 건수(`selectAddressesCnt`, PK 만 센다)와 목록(`TB_ZIPCODE` 와 조인)이 어긋나므로 함께 지운다.
  - `TB_ZIPCODE_LEGAL_DONG` : `SIDO_NM` 이 서울특별시·경기도인 행.
- 그래서 회원 가입·개인정보 수정의 주소 검색은 서울·경기 주소만 찾는다.
- 지우기 전에 서울·경기 외 주소였던 회원(146명 중 126명)의 우편번호·기본 주소는 서울·경기의 임의 주소로 바꿨다. 상세 주소는 그대로 두었다.
- 주소 DB 를 새로 넣을 때도 같은 기준으로 지운다. 시도코드 범위로 나눠 지우고(행이 많아 한 번에 지우면 언두가 커진다), 지운 뒤 공간을 돌려받는다.

      -- 시도코드마다 반복 (12, 26, 27, 28, 30, 31, 36, 43, 44, 47, 48, 50, 51, 52)
      DELETE FROM TB_ZIPCODE       WHERE ROAD_ADDR_MGT_NO >= '12' AND ROAD_ADDR_MGT_NO < '13' AND SIDO_NM NOT IN ('서울특별시', '경기도');
      DELETE FROM TB_ZIPCODE_JIBUN WHERE ROAD_ADDR_MGT_NO >= '12' AND ROAD_ADDR_MGT_NO < '13';
      -- 남은 것
      DELETE FROM TB_ZIPCODE       WHERE SIDO_NM NOT IN ('서울특별시', '경기도');
      DELETE FROM TB_ZIPCODE_JIBUN WHERE NOT ((ROAD_ADDR_MGT_NO LIKE '11%' OR ROAD_ADDR_MGT_NO LIKE '41%') AND SIDO_NM IN ('서울특별시', '경기도'));
      DELETE FROM TB_ZIPCODE_LEGAL_DONG WHERE SIDO_NM NOT IN ('서울특별시', '경기도');
      -- 공간 회수 : MySQL
      OPTIMIZE TABLE TB_ZIPCODE, TB_ZIPCODE_JIBUN, TB_ZIPCODE_LEGAL_DONG;
      -- 공간 회수 : PostgreSQL
      VACUUM (FULL, ANALYZE) TB_ZIPCODE;
      VACUUM (FULL, ANALYZE) TB_ZIPCODE_JIBUN;
      VACUUM (FULL, ANALYZE) TB_ZIPCODE_LEGAL_DONG;

  - 회원 주소(`TB_BOARD_USER.ADDRESS`)가 지울 지역에 있으면 먼저 서울·경기 주소로 바꾼다. 회원 테이블에는 도로명주소관리번호가 없어 `ADDRESS` 앞부분(시도명)으로 찾는다.
  - 언두(MySQL)는 `innodb_undo_log_truncate=ON` 이면 퍼지가 끝난 뒤 저절로 줄어든다. 바로 줄이려면 관리자 계정으로
    `ALTER UNDO TABLESPACE innodb_undo_001 SET INACTIVE` → (truncate 후) `SET ACTIVE` 를 실행한다. (`board_user` 에는 권한이 없다)
    PostgreSQL 은 언두 공간이 따로 없고 `VACUUM FULL` 로 돌려받는다. WAL 은 체크포인트 때 재활용된다.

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
