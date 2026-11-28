SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

CREATE TABLE `tb_zipcode` (
  `ROAD_ADDR_MGT_NO` varchar(26) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '도로명주소관리번호',
  `LEGAL_DONG_CD` char(10) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '법정동코드',
  `SIDO_NM` varchar(20) NOT NULL COMMENT '시도명',
  `SIGUNGU_NM` varchar(20) DEFAULT NULL COMMENT '시군구명 (세종특별자치시는 없음)',
  `LEGAL_EMD_NM` varchar(20) NOT NULL COMMENT '법정읍면동명',
  `LEGAL_RI_NM` varchar(20) DEFAULT NULL COMMENT '법정리명',
  `MOUNTAIN_YN` char(1) NOT NULL DEFAULT 'N' COMMENT '산 여부 (Y: 산, 원본 1)',
  `JIBUN_MAIN_NO` int unsigned NOT NULL COMMENT '지번 본번 (번지)',
  `JIBUN_SUB_NO` int unsigned NOT NULL DEFAULT '0' COMMENT '지번 부번 (호, 0 이면 없음)',
  `ROAD_NM_CD` char(12) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '도로명코드 (시군구코드 5 + 도로명번호 7)',
  `ROAD_NM` varchar(80) NOT NULL COMMENT '도로명',
  `UNDERGROUND_CD` char(1) NOT NULL DEFAULT '0' COMMENT '지하 여부 (0: 지상, 1: 지하, 2: 공중, 3: 수상)',
  `BULD_MAIN_NO` int unsigned NOT NULL COMMENT '건물 본번',
  `BULD_SUB_NO` int unsigned NOT NULL DEFAULT '0' COMMENT '건물 부번 (0 이면 없음)',
  `ADM_DONG_CD` char(10) CHARACTER SET ascii COLLATE ascii_bin DEFAULT NULL COMMENT '행정동코드',
  `ADM_DONG_NM` varchar(40) DEFAULT NULL COMMENT '행정동명',
  `ZIPCODE` char(5) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '우편번호 (기초구역번호)',
  `OLD_ROAD_ADDR` varchar(400) DEFAULT NULL COMMENT '이전 도로명주소',
  `EFFECTIVE_DATE` date DEFAULT NULL COMMENT '효력 발생일',
  `APT_YN` char(1) NOT NULL DEFAULT 'N' COMMENT '공동주택 여부 (Y: 공동주택, 원본 1)',
  `MOVE_REASON_CD` char(2) CHARACTER SET ascii COLLATE ascii_bin DEFAULT NULL COMMENT '이동 사유 코드 (변동분 전용, 전체분은 NULL)',
  `REG_BULD_NM` varchar(100) DEFAULT NULL COMMENT '건축물대장 건물명',
  `SIGUNGU_BULD_NM` varchar(100) DEFAULT NULL COMMENT '시군구용 건물명 (화면 표시용 건물명)',
  `REMARK` varchar(200) DEFAULT NULL COMMENT '비고',
  `ROAD_ADDR` varchar(200) NOT NULL COMMENT '도로명주소 (조합: 시도 시군구 [읍면] 도로명 [지하|공중|수상] 본번[-부번])',
  `JIBUN_ADDR` varchar(200) NOT NULL COMMENT '지번주소 (조합: 시도 시군구 읍면동 [리] [산]본번[-부번])',
  PRIMARY KEY (`ROAD_ADDR_MGT_NO`),
  KEY `IDX_ZIPCODE_ROAD_NM` (`ROAD_NM`,`BULD_MAIN_NO`,`BULD_SUB_NO`),
  KEY `IDX_ZIPCODE_JIBUN` (`LEGAL_DONG_CD`,`MOUNTAIN_YN`,`JIBUN_MAIN_NO`,`JIBUN_SUB_NO`),
  CONSTRAINT `CK_ZIPCODE_APT_YN` CHECK ((`APT_YN` in (_utf8mb4'Y',_utf8mb4'N'))),
  CONSTRAINT `CK_ZIPCODE_MOUNTAIN_YN` CHECK ((`MOUNTAIN_YN` in (_utf8mb4'Y',_utf8mb4'N'))),
  CONSTRAINT `CK_ZIPCODE_UNDERGROUND_CD` CHECK ((`UNDERGROUND_CD` in (_utf8mb4'0',_utf8mb4'1',_utf8mb4'2',_utf8mb4'3')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci ROW_FORMAT=COMPRESSED KEY_BLOCK_SIZE=4 COMMENT='도로명주소 (주소 DB 202610 전체분)';

SET FOREIGN_KEY_CHECKS = 1;
