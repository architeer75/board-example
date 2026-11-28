SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- 게시글
--   - PARENT_POST_ID : 답글(답변 게시글)이면 원글의 POST_ID, 일반 게시글이면 NULL. 답글은 한 단계뿐이다. (답글의 답글은 없다)
--     목록은 원글(PARENT_POST_ID IS NULL)만 페이지로 나누고 답글은 원글 바로 아래에 붙인다. 원글의 답글은 IDX_POST_PARENT 로 찾는다.
--     원글은 논리 삭제만 하므로 행이 남아 FK(ON DELETE RESTRICT)가 깨지지 않는다.
--   - SECRET_YN / SECRET_PASSWORD : 비밀글. 본문·댓글·첨부 파일은 작성자·관리자·답글의 원글 작성자·비밀번호를 맞힌 사용자만 본다.
--     비밀번호는 숫자 네 자리를 bcrypt 해시({bcrypt}$2a$10$..., 68자)로 저장한다. 경우의 수가 1만 개뿐이라 느린 해시로 둔다.

CREATE TABLE `tb_board_post` (
  `POST_ID` bigint NOT NULL AUTO_INCREMENT COMMENT '게시글 ID',
  `PARENT_POST_ID` bigint DEFAULT NULL COMMENT '원글 ID (답글이면 원글의 POST_ID, 일반 게시글이면 NULL)',
  `TITLE` varchar(200) NOT NULL COMMENT '제목',
  `CONTENT` text NOT NULL COMMENT '내용',
  `VIEW_CNT` int NOT NULL DEFAULT '0' COMMENT '조회수',
  `PINNED_YN` char(1) NOT NULL DEFAULT 'N' COMMENT '붙박이글 여부 (Y: 목록 상단 고정, 최대 5건)',
  `SECRET_YN` char(1) NOT NULL DEFAULT 'N' COMMENT '비밀글 여부 (Y: 작성자·관리자·비밀번호를 아는 사용자만 본문 열람)',
  `SECRET_PASSWORD` varchar(100) DEFAULT NULL COMMENT '비밀글 비밀번호 (숫자 네 자리의 bcrypt 해시, 비밀글이 아니면 NULL)',
  `DELETED_YN` char(1) NOT NULL DEFAULT 'N' COMMENT '삭제 여부 (Y: 삭제된 게시글, 논리 삭제)',
  `CREATED_AT` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  `CREATED_BY` varchar(30) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL COMMENT '등록자 ID (TB_BOARD_USER.USER_ID)',
  `UPDATED_AT` datetime DEFAULT NULL COMMENT '수정일시',
  `UPDATED_BY` varchar(30) CHARACTER SET ascii COLLATE ascii_general_ci DEFAULT NULL COMMENT '수정자 ID (TB_BOARD_USER.USER_ID)',
  PRIMARY KEY (`POST_ID`),
  KEY `IDX_POST_CREATED_AT` (`CREATED_AT`),
  KEY `IDX_POST_PINNED` (`PINNED_YN`),
  KEY `IDX_POST_PARENT` (`PARENT_POST_ID`),
  KEY `FK_POST_CREATED_BY` (`CREATED_BY`),
  KEY `FK_POST_UPDATED_BY` (`UPDATED_BY`),
  CONSTRAINT `FK_POST_PARENT` FOREIGN KEY (`PARENT_POST_ID`) REFERENCES `tb_board_post` (`POST_ID`) ON DELETE RESTRICT,
  CONSTRAINT `FK_POST_CREATED_BY` FOREIGN KEY (`CREATED_BY`) REFERENCES `tb_board_user` (`USER_ID`) ON DELETE RESTRICT,
  CONSTRAINT `FK_POST_UPDATED_BY` FOREIGN KEY (`UPDATED_BY`) REFERENCES `tb_board_user` (`USER_ID`) ON DELETE RESTRICT,
  CONSTRAINT `CK_POST_DELETED_YN` CHECK ((`DELETED_YN` in (_utf8mb4'Y',_utf8mb4'N'))),
  CONSTRAINT `CK_POST_PINNED_YN` CHECK ((`PINNED_YN` in (_utf8mb4'Y',_utf8mb4'N'))),
  CONSTRAINT `CK_POST_SECRET_YN` CHECK ((`SECRET_YN` in (_utf8mb4'Y',_utf8mb4'N')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='게시글';

SET FOREIGN_KEY_CHECKS = 1;
