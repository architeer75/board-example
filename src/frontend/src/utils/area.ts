import { useLocation } from 'react-router-dom';

/**
 * 화면 영역 : 일반 사용자 게시판(/)과 어드민(/admin)
 *
 * - 게시글 상세·글쓰기·글 수정 화면은 두 영역이 같은 컴포넌트를 쓴다. 이동할 주소만 영역에 맞춰 바꾼다.
 * - HashRouter 이므로 어드민 화면의 실제 주소는 /#/admin 이다. (/admin 으로 들어오면 서버·개발 서버가 /#/admin 으로 보낸다)
 */
export const ADMIN_BASE = '/admin';

export const ADMIN_LOGIN_PATH = `${ADMIN_BASE}/login`;

/** 어드민 화면 경로인지 (/admin, /admin/...) */
export function isAdminPath(path: string): boolean {
  return path === ADMIN_BASE || path.startsWith(`${ADMIN_BASE}/`);
}

export interface BoardPaths {
  /** 어드민 영역인지 */
  admin: boolean;
  /** 게시글 목록 */
  list: string;
  newPost: string;
  post: (postId: number) => string;
  editPost: (postId: number) => string;
  /** 답글 쓰기 (원글 ID) */
  replyPost: (postId: number) => string;
  /** 비밀글 비밀번호 입력 */
  secretPost: (postId: number) => string;
  /** 회원 정보 (어드민은 사용자 관리 상세) */
  user: (userId: string) => string;
}

export function boardPaths(admin: boolean): BoardPaths {
  const prefix = admin ? ADMIN_BASE : '';
  return {
    admin,
    list: admin ? `${ADMIN_BASE}/posts` : '/',
    newPost: `${prefix}/posts/new`,
    post: (postId) => `${prefix}/posts/${postId}`,
    editPost: (postId) => `${prefix}/posts/${postId}/edit`,
    replyPost: (postId) => `${prefix}/posts/${postId}/reply`,
    secretPost: (postId) => `${prefix}/posts/${postId}/secret`,
    user: (userId) => `${prefix}/users/${encodeURIComponent(userId)}`,
  };
}

/** 작성자 이름·사진 링크(회원 정보로 이동)의 풍선 도움말 */
export function writerLinkTitle(admin: boolean): string {
  return admin ? '사용자 관리에서 보기' : '회원 정보 보기';
}

/** 현재 화면 영역의 게시판 주소 */
export function useBoardPaths(): BoardPaths {
  const { pathname } = useLocation();
  return boardPaths(isAdminPath(pathname));
}
