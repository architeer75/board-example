# board

## 1. 개요
게시판 샘플 프로젝트다. 회원 가입·로그인부터 게시글·답글·댓글·첨부 파일 작성, 관리자 백오피스까지
일반적인 게시판 서비스에 필요한 기능을 갖추고 있다.
개발자에게 개발 표준과 예제 코드를 보여 주는 것이 목적이므로 코드·주석에 구현 이유까지 적어 두었다.

상세 문서
- [기능 명세](docs/features.md) : 기능별 화면 동작, API, 오류 코드, 구현 위치
- [운영 구성](docs/operation.md) : 프로파일(local / dev / prod), Nginx, MySQL / PostgreSQL 이중 DB
- [개발 가이드](docs/development.md) : API 테스트, 빌드, 주석 작성 규칙, 코딩 컨벤션

## 2. 기능 요건

### (1) 회원
- 회원 가입 : 아이디·비밀번호·이름·이메일·주소·사진을 입력해 가입한다. 주소는 도로명·지번 검색으로 고른다.
- 회원 정보 : 다른 회원의 사진·이름·이메일·주소(시도·시군구까지)를 본다.
- 개인정보 수정 : 본인의 사진·이메일·주소·비밀번호를 바꾼다.

### (2) 로그인
- 아이디·비밀번호로 로그인하고, 아이디 기억하기를 쓸 수 있다.
- 로그인 상태 유지 : 브라우저를 닫아도 일정 기간(기본 14일) 자동으로 로그인한다.
- 비밀번호를 연속으로 틀리면(기본 5회) 계정이 잠긴다.

### (3) 게시글
- 게시글을 쓰고, 보고, 고치고, 지운다. 작성자 본인만 고치거나 지울 수 있다.
- 목록 : 제목·내용·작성자 검색, 열 머리글을 눌러 정렬, 페이지당 건수 선택, 열 너비 조절을 할 수 있다.
- 답글 : 게시글에 답하는 게시글을 단다. (1단계)
- 비밀글 : 숫자 네 자리 비밀번호를 걸어 작성자·관리자 외에는 비밀번호를 알아야 볼 수 있다.
- 첨부 파일 : 게시글을 등록할 때 파일을 첨부하고, 상세 화면에서 내려받는다.
- 붙박이글(공지) : 관리자가 지정한 글(최대 5개)이 목록 맨 위에 항상 보인다.

### (4) 댓글
- 게시글에 댓글을 달고, 댓글에 다시 댓글을 단다. (최대 6단계)

### (5) 어드민 (관리자 화면, `/admin`)
- 관리자만 로그인할 수 있는 별도 화면이다.
- 게시글 관리 : 다른 사람의 글·댓글 수정·삭제, 공지 등록, 여러 건 한꺼번에 삭제, 엑셀 다운로드,
  엑셀 업로드로 게시글 일괄 등록(진행률 표시)을 할 수 있다.
- 사용자 관리 : 회원 목록 검색, 권한(일반·관리자)·상태(정상·잠김·탈퇴) 변경, 잠금 해제, 사진 변경을 할 수 있다.

### (6) 공통
- 다국어 메시지 : 브라우저 언어에 따라 한국어·영어·독일어·프랑스어·중국어·일본어로 안내한다.
- 요청 추적 ID : 한 요청의 모든 로그에 같은 ID 를 남겨 문제를 추적한다.
- 반응형 화면 : PC 와 스마트폰 폭에서 모두 쓸 수 있다.

## 3. 프로젝트 소개

### (1) 언어 및 프레임워크
| 구분 | 내용 |
|---|---|
| 백엔드 | Java 21, Spring Boot 3.5, Spring Security(세션), MyBatis 3 |
| DB | MySQL 9.x 또는 PostgreSQL 18.x (실행할 때 선택) |
| 프론트엔드 | React 19, TypeScript 7, Vite 8, axios, react-router-dom 7 |
| 기타 | springdoc(Swagger), Jasypt(설정 암호화), P6Spy(SQL 로그), FastExcel(엑셀), Lombok |
| 빌드 | Gradle 또는 Maven (같은 결과물) |
| 코딩 규칙 | 네이버 Java 코딩 컨벤션 (Checkstyle, Spotless 로 빌드 때 검사) |

### (2) 폴더 구조
```
board-example/
├─ src/main/java/com/example/
│   ├─ base/        공통 기반 (설정, 인증, 예외 처리, 필터, 유틸 등 업무와 무관한 코드)
│   └─ board/       업무 (게시판, 회원, 우편번호, 어드민)
│                   controller → service → mapper 계층
├─ src/main/resources/
│   ├─ application.yml   설정 (local / dev / prod 프로파일)
│   ├─ sqlmap/           SQL 매퍼 XML (mysql/, postgresql/)
│   └─ message/          다국어 메시지
├─ src/test/        단위 테스트 (JUnit 5, Mockito)
├─ src/frontend/    React 화면 (백엔드 src/main 과 나란히 둔다. src/main/frontend 는 백엔드 소스로 오해하기 쉽다)
│   ├─ src/         api/ (API 호출), pages/ (화면), components/ (공통 부품), types/, utils/
│   └─ tools/       이미지 생성 스크립트 (로딩 표시, 회원 기본 사진)
├─ docs/            상세 문서 (기능 명세, 운영 구성, 개발 가이드)
│   └─ test-api/    API 테스트 (IntelliJ HTTP Client, .http)
├─ rule-config/     Checkstyle·포맷터 규칙
├─ build.gradle     Gradle 빌드
└─ pom.xml          Maven 빌드
```

## 4. 실행 방법

### 준비
- JDK 21, Node.js, MySQL 9.x(또는 PostgreSQL 18.x)
- DB 에 테이블과 데이터를 만든다. (샘플 사용자 비밀번호는 모두 `1`, 예: `system` / `1`)
- DB 접속 정보는 Jasypt 로 암호화되어 있으므로 환경변수 `JASYPT_ENCRYPTOR_PASSWORD` 에 키를 등록한다.
  키는 환경변수로만 받는다. `-Djasypt.encryptor.password`, `--jasypt.encryptor.password`, 설정 파일로 주면 `ps -ef` 등에 키가 보이므로 기동하지 않는다.

### 개발 환경 (local)
1. 백엔드 실행 : IntelliJ 에서 `com.example.BoardApplication` 실행 → http://localhost:8080 (Swagger : `/api/swagger`)
   - PostgreSQL 을 쓰려면 VM 옵션에 `-Dusedb=postgresql` 을 준다. (없으면 MySQL)
2. 프론트엔드 실행
   ```
   cd src/frontend
   npm ci
   npm run dev
   ```
3. http://localhost:9090 접속 (어드민 : http://localhost:9090/admin)

### 빌드 후 실행 (dev / prod)
화면까지 포함한 jar 하나를 만들어 실행한다.
```
gradle build                     # 또는 mvnw package
java -jar build/libs/board-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev
```
- http://{서버 주소}:8080 으로 접속한다.
- prod 도 dev 와 같이 `board.datasource.{mysql|postgresql}` 에 Jasypt `ENC(...)` 로 암호화해 둔다. (실행 시 `JASYPT_ENCRYPTOR_PASSWORD` 필요)
