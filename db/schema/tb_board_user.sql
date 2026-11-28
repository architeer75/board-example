SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- 사용자
--   - PHOTO : 사진 파일(PNG·JPG) 내용을 그대로 담는 BLOB 이다. 최대 크기는 board.user.photo.max-size(10MB)다.
--     MySQL BLOB 형식별 최대 크기 TINYBLOB 255B, BLOB 64KB, MEDIUMBLOB 16MB, LONGBLOB 4GB 중
--     10MB 가 들어가는 가장 작은 MEDIUMBLOB 을 쓴다. (BLOB 은 증명 사진 한 장도 넘치기 쉽고, LONGBLOB 은 한도가 쓸데없이 크다)
--     사진을 올리지 않으면 기본 사진(사람 실루엣 PNG)을 넣으므로 NOT NULL 이다.
--     BLOB 은 기본값을 둘 수 없으므로(MySQL 8.0.13 의 식 기본값은 쓰지 않는다) 애플리케이션이 늘 값을 넣는다.
--   - 사진은 목록·회원 정보 조회에서 읽지 않고 사진 조회(UserMapper.selectPhoto)에서만 읽는다.
--     한 번에 보내는 패킷이 max_allowed_packet(MySQL 8.0 기본 64MB)보다 크면 안 되므로 한도를 그 아래로 둔다.

CREATE TABLE `tb_board_user` (
  `USER_ID` varchar(30) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL COMMENT '사용자 ID = 로그인 ID (대소문자 구분 없음)',
  `PASSWORD` varchar(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '비밀번호 (BCrypt 등, NULL 이면 로그인 불가)',
  `USER_NAME` varchar(50) NOT NULL COMMENT '사용자명 (화면에 표시하는 닉네임)',
  `EMAIL` varchar(100) DEFAULT NULL COMMENT '이메일',
  `ZIPCODE` char(5) CHARACTER SET ascii COLLATE ascii_bin DEFAULT NULL COMMENT '우편번호',
  `ADDRESS` varchar(200) DEFAULT NULL COMMENT '기본 주소 (도로명주소)',
  `ADDRESS_DETAIL` varchar(100) DEFAULT NULL COMMENT '상세 주소 (동·호수 등, 사용자 입력)',
  `PHOTO` mediumblob NOT NULL COMMENT '사진 (PNG·JPG 파일 내용, 최대 10MB, 올리지 않으면 기본 사진)',
  `USER_ROLE` varchar(20) NOT NULL DEFAULT 'USER' COMMENT '권한 (USER: 일반, ADMIN: 관리자)',
  `USER_STATUS` varchar(20) NOT NULL DEFAULT 'ACTIVE' COMMENT '상태 (ACTIVE: 정상, LOCKED: 잠김, WITHDRAWN: 탈퇴)',
  `LOGIN_FAIL_CNT` int NOT NULL DEFAULT '0' COMMENT '연속 로그인 실패 횟수',
  `LAST_LOGIN_AT` datetime DEFAULT NULL COMMENT '마지막 로그인 일시',
  `PASSWORD_CHANGED_AT` datetime DEFAULT NULL COMMENT '비밀번호 변경 일시',
  `CREATED_AT` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  `CREATED_BY` varchar(30) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL COMMENT '등록자 ID (TB_BOARD_USER.USER_ID)',
  `UPDATED_AT` datetime DEFAULT NULL COMMENT '수정일시',
  `UPDATED_BY` varchar(30) CHARACTER SET ascii COLLATE ascii_general_ci DEFAULT NULL COMMENT '수정자 ID (TB_BOARD_USER.USER_ID)',
  PRIMARY KEY (`USER_ID`),
  UNIQUE KEY `UK_USER_NAME` (`USER_NAME`),
  UNIQUE KEY `UK_USER_EMAIL` (`EMAIL`),
  KEY `FK_USER_CREATED_BY` (`CREATED_BY`),
  KEY `FK_USER_UPDATED_BY` (`UPDATED_BY`),
  CONSTRAINT `FK_USER_CREATED_BY` FOREIGN KEY (`CREATED_BY`) REFERENCES `tb_board_user` (`USER_ID`) ON DELETE RESTRICT,
  CONSTRAINT `FK_USER_UPDATED_BY` FOREIGN KEY (`UPDATED_BY`) REFERENCES `tb_board_user` (`USER_ID`) ON DELETE RESTRICT,
  CONSTRAINT `CK_USER_LOGIN_FAIL_CNT` CHECK ((`LOGIN_FAIL_CNT` >= 0)),
  CONSTRAINT `CK_USER_ROLE` CHECK ((`USER_ROLE` in (_utf8mb4'USER',_utf8mb4'ADMIN'))),
  CONSTRAINT `CK_USER_STATUS` CHECK ((`USER_STATUS` in (_utf8mb4'ACTIVE',_utf8mb4'LOCKED',_utf8mb4'WITHDRAWN')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='사용자';

SET FOREIGN_KEY_CHECKS = 1;
