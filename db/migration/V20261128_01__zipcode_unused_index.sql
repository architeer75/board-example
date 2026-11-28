-- 도로명주소 : 쓰지 않는 인덱스 삭제. 기존 DB 에 적용한다. (새로 만드는 DB 는 db/schema/tb_zipcode.sql)
--   - 주소 검색(sqlmap/mysql/board/ZipcodeMapper.xml)은 도로명(IDX_ZIPCODE_ROAD_NM)·지번(IDX_ZIPCODE_JIBUN) 조건과
--     도로명주소관리번호(PK)로만 TB_ZIPCODE 를 찾는다. 우편번호·도로명코드로 거르는 조회는 없다.
--   - 640만 행 테이블이라 두 인덱스가 수백 MB 를 차지한다. (PostgreSQL 기준 IDX_ZIPCODE_ROAD_NM_CD 249MB, IDX_ZIPCODE_ZIPCODE 138MB)
--   - 우편번호 검색 같은 기능을 추가하면 그 조회에 맞는 인덱스를 다시 만든다.
--   - PostgreSQL 은 db/postgresql/migration/V20261128_01__zipcode_unused_index.sql

ALTER TABLE TB_ZIPCODE
    DROP INDEX IDX_ZIPCODE_ZIPCODE,
    DROP INDEX IDX_ZIPCODE_ROAD_NM_CD;
