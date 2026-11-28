-- 답글(답변 게시글) : 원글 ID 컬럼 추가. 기존 DB 에 적용한다. (새로 만드는 DB 는 db/schema/tb_board_post.sql)
--   - PARENT_POST_ID : 답글이면 원글의 POST_ID, 일반 게시글이면 NULL. 기존 게시글은 모두 일반 게시글(NULL)이다.
--   - IDX_POST_PARENT : 원글의 답글 조회(목록·검색·삭제)에 쓴다. FK 도 이 인덱스를 쓴다.
--   - 원글은 논리 삭제만 하므로 행이 남아 FK(ON DELETE RESTRICT)가 깨지지 않는다.

ALTER TABLE TB_BOARD_POST
    ADD COLUMN PARENT_POST_ID BIGINT NULL COMMENT '원글 ID (답글이면 원글의 POST_ID, 일반 게시글이면 NULL)' AFTER POST_ID,
    ADD KEY IDX_POST_PARENT (PARENT_POST_ID),
    ADD CONSTRAINT FK_POST_PARENT FOREIGN KEY (PARENT_POST_ID) REFERENCES TB_BOARD_POST (POST_ID) ON DELETE RESTRICT;
