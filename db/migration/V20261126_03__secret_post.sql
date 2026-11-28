-- 비밀글 : 비밀글 여부·비밀번호 컬럼 추가. 기존 DB 에 적용한다. (새로 만드는 DB 는 db/schema/tb_board_post.sql)
--   - SECRET_YN : 비밀글 여부. 기존 게시글은 모두 일반 글('N')이다.
--   - SECRET_PASSWORD : 숫자 네 자리 비밀번호의 bcrypt 해시({bcrypt}$2a$10$..., 68자). 비밀글이 아니면 NULL

ALTER TABLE TB_BOARD_POST
    ADD COLUMN SECRET_YN CHAR(1) NOT NULL DEFAULT 'N' COMMENT '비밀글 여부 (Y: 작성자·관리자·비밀번호를 아는 사용자만 본문 열람)' AFTER PINNED_YN,
    ADD COLUMN SECRET_PASSWORD VARCHAR(100) NULL COMMENT '비밀글 비밀번호 (숫자 네 자리의 bcrypt 해시, 비밀글이 아니면 NULL)' AFTER SECRET_YN,
    ADD CONSTRAINT CK_POST_SECRET_YN CHECK (SECRET_YN IN ('Y', 'N'));
