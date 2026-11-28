SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- 자동 로그인(로그인 상태 유지) 토큰
--   - 쿠키(BOARD_REMEMBER_ME)에는 "SERIES:토큰" 을 내려 주고, DB 에는 토큰의 SHA-256 해시만 저장한다. (DB 가 유출돼도 쿠키를 만들 수 없다)
--   - 자동 로그인할 때마다 토큰을 새로 바꾼다. 이전 토큰(PREV_TOKEN_HASH)은 동시에 온 요청을 위해 잠깐(ROTATED_AT 후 30초)만 받는다.
--     그 밖에 SERIES 는 맞는데 토큰이 다르면 쿠키가 복제된 것으로 보고 그 사용자의 토큰을 모두 지운다.
--   - 사용자의 데이터(등록자·수정자)가 아니라 로그인 수단이므로 CREATED_BY/UPDATED_BY 를 두지 않고, 사용자를 삭제하면 함께 지운다(ON DELETE CASCADE).
CREATE TABLE IF NOT EXISTS `TB_BOARD_LOGIN_TOKEN` (
    `SERIES` varchar(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '토큰 시리즈 (쿠키 앞부분, 무작위 값, 바뀌지 않는다)',
    `USER_ID` varchar(30) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL COMMENT '사용자 ID (TB_BOARD_USER.USER_ID)',
    `TOKEN_HASH` char(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '현재 토큰의 SHA-256 해시 (16진수)',
    `PREV_TOKEN_HASH` char(64) CHARACTER SET ascii COLLATE ascii_bin DEFAULT NULL COMMENT '직전 토큰의 SHA-256 해시 (바꾼 직후 동시 요청 허용용)',
    `ROTATED_AT` datetime DEFAULT NULL COMMENT '토큰을 마지막으로 바꾼 일시',
    `EXPIRES_AT` datetime NOT NULL COMMENT '만료 일시 (자동 로그인할 때마다 board.auth.remember-me-days 만큼 늘어난다)',
    `LAST_USED_AT` datetime DEFAULT NULL COMMENT '마지막 자동 로그인 일시',
    `CLIENT_IP` varchar(45) CHARACTER SET ascii COLLATE ascii_bin DEFAULT NULL COMMENT '마지막 사용 클라이언트 IP',
    `USER_AGENT` varchar(500) DEFAULT NULL COMMENT '마지막 사용 브라우저 (User-Agent)',
    `CREATED_AT` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '발급 일시',
    PRIMARY KEY (`SERIES`),
    KEY `FK_LOGIN_TOKEN_USER` (`USER_ID`),
    CONSTRAINT `FK_LOGIN_TOKEN_USER` FOREIGN KEY (`USER_ID`) REFERENCES `TB_BOARD_USER` (`USER_ID`) ON DELETE CASCADE
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='자동 로그인 토큰';

SET FOREIGN_KEY_CHECKS = 1;
