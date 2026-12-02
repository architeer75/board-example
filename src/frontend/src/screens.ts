import { matchPath } from 'react-router-dom';

/**
 * 화면 ID 목록. API 요청 헤더 X-Screen-Id 로 보내며 서버 요청/응답 로그(HttpInterceptor)의 Screen ID 로 찍힌다.
 *  - 형식: 영문 대문자, 숫자, 하이픈 (서버는 영문/숫자/._- 50자 이내만 받는다)
 *  - 화면(라우트)을 추가하면 여기에도 추가한다. 위에서부터 처음 맞는 경로를 쓰므로
 *    고정 경로(/posts/new)를 변수 경로(/posts/:postId)보다 먼저 둔다.
 */
const SCREENS: { path: string; id: string }[] = [
  { path: '/admin/login', id: 'ADMIN-LOGIN' },
  { path: '/admin', id: 'ADMIN-HOME' },
  { path: '/admin/posts', id: 'ADMIN-POST-LIST' },
  { path: '/admin/posts/new', id: 'ADMIN-POST-NEW' },
  { path: '/admin/posts/:postId/edit', id: 'ADMIN-POST-EDIT' },
  { path: '/admin/posts/:postId/reply', id: 'ADMIN-POST-REPLY' },
  { path: '/admin/posts/:postId/secret', id: 'ADMIN-POST-SECRET' },
  { path: '/admin/posts/:postId', id: 'ADMIN-POST-DETAIL' },
  { path: '/admin/users', id: 'ADMIN-USER-LIST' },
  { path: '/admin/users/:userId', id: 'ADMIN-USER-DETAIL' },
  { path: '/login', id: 'LOGIN' },
  { path: '/signup', id: 'USER-SIGNUP' },
  { path: '/users/:userId', id: 'USER-DETAIL' },
  { path: '/my-info', id: 'USER-MY-INFO' },
  { path: '/', id: 'BOARD-LIST' },
  { path: '/posts/new', id: 'BOARD-POST-NEW' },
  { path: '/posts/:postId/edit', id: 'BOARD-POST-EDIT' },
  { path: '/posts/:postId/reply', id: 'BOARD-POST-REPLY' },
  { path: '/posts/:postId/secret', id: 'BOARD-POST-SECRET' },
  { path: '/posts/:postId', id: 'BOARD-DETAIL' },
];

/** 현재 화면 ID. HashRouter 이므로 location.hash(#/posts/3)의 경로로 찾는다. 목록에 없으면 undefined */
export function currentScreenId(): string | undefined {
  const path = window.location.hash.replace(/^#/, '').split('?')[0] || '/';
  return SCREENS.find((screen) => matchPath({ path: screen.path, end: true }, path))?.id;
}
