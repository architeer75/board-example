package com.example.board.mapper;

import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.example.board.domain.MyInfoUpdateVo;
import com.example.board.domain.UserSignupVo;
import com.example.board.domain.UserVo;

/**
 * UserMapper.java
 * @Description
 * <pre>
 *     회원 MyBatis 매퍼 (SQL: sqlmap/{mysql,postgresql}/board/UserMapper.xml)
 * </pre>
 * @Author iwlee
 * @Since 2026.11.12
 * @Modification
 * <pre>
 * ===========================================================
 * DATE              AUTHOR              NOTE
 * -----------------------------------------------------------
 * 2026.11.12        iwlee               최초 생성
 * 2026.11.12        iwlee               사용자 ID 를 로그인 ID(문자열)로 변경 (일련번호 USER_ID 제거)
 * 2026.11.25        iwlee               개인정보 수정(이메일 중복, 비밀번호 확인, 수정) 추가
 * 2026.11.26        iwlee               메서드 주석을 Javadoc 표준으로 정리 (요약, param·return 태그)
 * 2026.11.26        iwlee               회원 사진(BLOB) 조회·수정 추가
 * 2026.11.26        iwlee               사진 조회 반환형을 {@code Optional<byte[]>} 로 변경 (배열 반환은 여러 행 조회로 처리되어 오류)
 * 2026.11.27        iwlee               SQL 위치를 DB 별 폴더(sqlmap/{mysql,postgresql})로 변경
 * </pre>
 */
@Mapper
public interface UserMapper {

	/**
	 * 사용자 ID(= 로그인 ID)를 이미 쓰고 있는지 확인한다. (대소문자 구분 없음)
	 * @param userId 사용자 ID
	 * @return 쓰고 있으면 true
	 */
	boolean existsUserId(@Param("userId") String userId);

	/**
	 * 사용자 이름을 이미 쓰고 있는지 확인한다.
	 * @param userName 사용자 이름
	 * @return 쓰고 있으면 true
	 */
	boolean existsUserName(@Param("userName") String userName);

	/**
	 * 이메일을 이미 쓰고 있는지 확인한다.
	 * @param email 이메일
	 * @return 쓰고 있으면 true
	 */
	boolean existsEmail(@Param("email") String email);

	/**
	 * 회원을 등록한다. (USER / ACTIVE) 등록자(CREATED_BY)는 본인이다.
	 * @param user 가입 정보 (비밀번호는 해시)
	 * @return 등록한 행 수
	 */
	int insertUser(UserSignupVo user);

	/**
	 * 본인을 뺀 다른 사용자가 쓰는 이메일인지 확인한다.
	 * @param email 이메일
	 * @param userId 본인 사용자 ID
	 * @return 다른 사용자가 쓰고 있으면 true
	 */
	boolean existsEmailOfOthers(@Param("email") String email, @Param("userId") String userId);

	/**
	 * 비밀번호 해시를 조회한다. (현재 비밀번호 확인용)
	 * @param userId 사용자 ID
	 * @return 비밀번호 해시 ({@code {bcrypt}...}), 없는 사용자면 null
	 */
	String selectPassword(@Param("userId") String userId);

	/**
	 * 개인정보(이메일, 주소, 비밀번호)를 수정한다.
	 * @param myInfo 바꿀 정보 (비밀번호가 null 이면 바꾸지 않는다)
	 * @return 바뀐 행 수
	 */
	int updateMyInfo(MyInfoUpdateVo myInfo);

	/**
	 * 회원 정보를 조회한다. (비밀번호, 사진 BLOB 제외)
	 * @param userId 사용자 ID
	 * @return 회원 정보, 없으면 null
	 */
	UserVo selectUser(@Param("userId") String userId);

	/**
	 * 회원 사진(BLOB)만 조회한다. 사진이 필요한 요청에서만 읽도록 다른 조회와 나눈다.
	 * 반환형을 {@code byte[]} 로 두면 안 된다. MyBatis 는 배열 반환형을 "여러 행 조회"로 보고
	 * 행마다 {@code byte} 원소 하나로 넣으려다 {@code IllegalArgumentException: argument type mismatch} 가 난다.
	 * {@code Optional} 로 감싸면 한 행 조회(selectOne)가 되고 행의 값({@code byte[]})이 그대로 담긴다.
	 * @param userId 사용자 ID
	 * @return 사진 바이트, 없는 사용자면 빈 Optional
	 */
	Optional<byte[]> selectPhoto(@Param("userId") String userId);

	/**
	 * 회원 사진(BLOB)을 바꾼다. 수정자(UPDATED_BY)는 CommonColumnInterceptor 가 채운다.
	 * @param userId 사용자 ID
	 * @param photo 새 사진 바이트 (기본 사진으로 되돌릴 때는 기본 사진)
	 * @return 바뀐 행 수 (없는 사용자면 0)
	 */
	int updatePhoto(@Param("userId") String userId, @Param("photo") byte[] photo);
}
