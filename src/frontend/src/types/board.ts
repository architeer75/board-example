export interface Post {
  postId: number;
  /** 원글 ID. 값이 있으면 답글이다. (답글의 답글은 없다) */
  parentPostId: number | null;
  /** 목록 번호 (검색 결과 안의 등록 순번, 목록 조회에서만 내려온다) */
  rowNo?: number;
  title: string;
  content?: string;
  writer: string;
  /** 작성자 ID (TB_BOARD_USER.USER_ID = 로그인 ID). 로그인 사용자와 같아야 수정·삭제할 수 있다. */
  createdBy: string;
  viewCnt: number;
  /** 붙박이글 여부 (목록 모든 페이지 맨 위에 고정) */
  pinned: boolean;
  /** 비밀글 여부 (목록 제목 앞 자물쇠. 작성자·관리자·원글 작성자 외에는 비밀번호를 맞혀야 본문을 본다) */
  secret: boolean;
  commentCnt: number;
  /** 첨부 파일 여부 (목록 제목 옆 클립 아이콘) */
  hasFile: boolean;
  createdAt: string;
  updatedAt: string | null;
  /** 답글이면 원글 제목 (상세 응답에만, 원글이 삭제되었으면 null) */
  parentTitle?: string | null;
  /** 원글이면 답글 수 (상세 응답에만) */
  replyCnt?: number;
  /** 붙박이글 바로 아래에 보여 줄 답글 (붙박이글 응답에만, 등록 순. 일반 목록은 답글을 행으로 펼쳐 보낸다) */
  replies?: Post[];
  /** 상세/등록/수정 응답에만 포함된다. */
  files?: BoardFile[];
}

export interface BoardFile {
  fileId: number;
  postId: number;
  originFileName: string;
  fileSize: number;
  createdAt: string;
}

/** 작성자는 로그인 사용자이므로 입력하지 않는다. */
export interface PostForm {
  title: string;
  content: string;
  /**
   * 붙박이글로 등록 (관리자만, 어드민 화면에서만 보낸다. 최대 MAX_PINNED_POSTS 개, 초과 시 409 PINNED_LIMIT_EXCEEDED)
   * 생략하면 등록은 일반 글, 수정은 기존 값 그대로다.
   */
  pinned?: boolean;
  /** 답글을 등록할 원글 ID (등록 때만) */
  parentPostId?: number;
  /** 비밀글로 등록. 수정에서 생략하면 그대로 둔다. */
  secret?: boolean;
  /** 비밀글 비밀번호 : 숫자 네 자리 (SECRET_PASSWORD_PATTERN). 비밀글 수정에서 생략하면 기존 비밀번호 유지 */
  secretPassword?: string;
}

/** 비밀글 비밀번호 형식 : 숫자 네 자리 (서버 BoardPostVo.secretPassword 의 @Pattern 과 같다) */
export const SECRET_PASSWORD_PATTERN = /^\d{4}$/;

/** 비밀글 비밀번호 안내 문구 (서버 메시지 valid.secret.password 와 같다) */
export const SECRET_PASSWORD_HINT = '비밀번호는 네 자리 숫자로만 입력 가능합니다.';

export interface BoardComment {
  commentId: number;
  postId: number;
  parentId: number | null;
  depth: number;
  content: string;
  writer: string;
  /** 작성자 사진 버전 (마지막 수정 시각, 초). 사진 주소에 ?v= 로 붙인다. (utils/photo.ts userPhotoUrl) */
  writerPhotoVersion: number;
  /** 작성자 ID (= 로그인 ID). 로그인 사용자와 같아야 수정·삭제할 수 있다. */
  createdBy: string;
  createdAt: string;
  updatedAt: string | null;
}

export interface CommentForm {
  content: string;
  parentId?: number | null;
}

/** 로그인 사용자 세션 (서버 UserSessionVo) */
export interface LoginUser {
  /** 사용자 ID = 로그인 ID */
  userId: string;
  userName: string;
  email: string | null;
  userRole: string;
  userIp: string;
  loginAt: string;
  /**
   * 자동 로그인(로그인 상태 유지 쿠키)으로 만든 세션인지.
   * 이 세션은 관리자 계정이라도 관리자 기능을 쓸 수 없다. (어드민은 관리자 로그인으로 비밀번호를 다시 확인, 서버 403 ADMIN_REAUTH_REQUIRED)
   */
  autoLogin: boolean;
}

/** 회원 가입 입력값 (서버 UserSignupVo). 가입은 항상 일반 사용자(USER)다. */
export interface SignupForm {
  /** 사용자 ID = 로그인 ID */
  userId: string;
  password: string;
  /** 비밀번호 확인 (password 와 같아야 한다) */
  passwordConfirm: string;
  userName: string;
  email: string;
  /** 주소 검색 팝업에서 고른 도로명주소관리번호 (우편번호·기본 주소는 서버가 채운다) */
  roadAddrMgtNo: string;
  /** 상세 주소 (선택) */
  addressDetail: string;
}

/** 개인정보 수정 요청 (서버 MyInfoUpdateVo). 로그인한 본인만 바꾼다. */
export interface MyInfoForm {
  email: string;
  /** 주소 검색으로 새 주소를 고른 경우만. 비우면 우편번호·기본 주소는 그대로 두고 상세 주소만 바꾼다. */
  roadAddrMgtNo: string;
  /** 상세 주소 (비우면 지운다) */
  addressDetail: string;
  /** 현재 비밀번호 (새 비밀번호를 정할 때만 필요) */
  currentPassword: string;
  /** 새 비밀번호 (비우면 바꾸지 않는다) */
  password: string;
  /** 새 비밀번호 확인 (password 와 같아야 한다) */
  passwordConfirm: string;
}

/** 도로명주소 검색 결과 (서버 ZipcodeVo) */
export interface Address {
  roadAddrMgtNo: string;
  zipcode: string;
  /** 도로명주소 (예: 서울특별시 종로구 세종대로 209) */
  roadAddr: string;
  /** 지번주소 (예: 서울특별시 종로구 세종로 77-6) */
  jibunAddr: string;
  buildingName: string | null;
  /** 참고항목 (예: (세종로, 정부서울청사)) */
  roadAddrRef: string | null;
}

/** 회원 정보 (서버 UserVo) */
export interface UserInfo {
  /** 사용자 ID = 로그인 ID */
  userId: string;
  userName: string;
  email: string | null;
  /** USER: 일반, ADMIN: 관리자 */
  userRole: string;
  /** ACTIVE: 정상, LOCKED: 잠김, WITHDRAWN: 탈퇴 */
  userStatus: string;
  /** 우편번호 (본인·관리자만) */
  zipcode: string | null;
  /** 기본 주소 (다른 사용자에게는 시도·시군구까지만) */
  address: string | null;
  /** 상세 주소 (본인·관리자만) */
  addressDetail: string | null;
  /** 주소 일부만 받았는지 (다른 사용자의 회원 정보) */
  addressMasked: boolean;
  /** 가입일시 */
  createdAt: string;
  /** 사진 버전 (마지막 수정 시각, 초). 사진 주소에 ?v= 로 붙인다. (utils/photo.ts userPhotoUrl) */
  photoVersion: number;
}

export interface Paging<T> {
  content: T[];
  page: number;
  size: number;
  totalCount: number;
  totalPages: number;
}

export type SearchType = '' | 'title' | 'content' | 'titleContent' | 'writer';

/** 목록 정렬 컬럼 : 번호, 제목, 작성자, 작성일, 조회 */
export type SortKey = 'no' | 'title' | 'writer' | 'createdAt' | 'viewCnt';

export type SortOrder = 'asc' | 'desc';

/** [어드민] 사용자 목록 정렬 컬럼 (서버 AdminSearchVo.sort) */
export type AdminUserSortKey =
  | 'userId'
  | 'userName'
  | 'email'
  | 'userRole'
  | 'userStatus'
  | 'loginFailCnt'
  | 'postCnt'
  | 'lastLoginAt'
  | 'createdAt';

export const MAX_COMMENT_DEPTH = 6;

/** 붙박이글 최대 개수 (서버 BoardServiceImpl.MAX_PINNED_POSTS 와 같아야 한다) */
export const MAX_PINNED_POSTS = 5;

/** 회원 사진 최대 크기 10MB (서버 application.yml 의 board.user.photo.max-size 와 같아야 한다) */
export const MAX_PHOTO_BYTES = 10 * 1024 * 1024;

/** 권한 (TB_BOARD_USER.USER_ROLE) */
export type UserRole = 'USER' | 'ADMIN';

/** 상태 (TB_BOARD_USER.USER_STATUS) */
export type UserStatus = 'ACTIVE' | 'LOCKED' | 'WITHDRAWN';

export const USER_ROLE_LABELS: Record<string, string> = { USER: '일반 사용자', ADMIN: '관리자' };

export const USER_STATUS_LABELS: Record<string, string> = { ACTIVE: '정상', LOCKED: '잠김', WITHDRAWN: '탈퇴' };

/** [어드민] 사용자 정보 (서버 AdminVo) */
export interface AdminUser {
  /** 사용자 ID = 로그인 ID */
  userId: string;
  userName: string;
  email: string | null;
  zipcode: string | null;
  address: string | null;
  addressDetail: string | null;
  userRole: UserRole;
  userStatus: UserStatus;
  /** 연속 로그인 실패 횟수 (서버 board.auth.max-login-fail 에 이르면 잠긴다) */
  loginFailCnt: number;
  lastLoginAt: string | null;
  passwordChangedAt: string | null;
  /** 작성한 게시글 수 (삭제된 게시글 제외) */
  postCnt: number;
  /** 작성한 댓글 수 (삭제된 게시글의 댓글 제외) */
  commentCnt: number;
  /** 사진 버전 (UserInfo.photoVersion 과 같다) */
  photoVersion: number;
  /** 가입일시 */
  createdAt: string;
  createdBy: string;
  updatedAt: string | null;
  updatedBy: string | null;
}

/** [어드민] 사용자 권한·상태 변경 (서버 AdminUpdateVo) */
export interface AdminUserUpdate {
  userRole: UserRole;
  userStatus: UserStatus;
}
