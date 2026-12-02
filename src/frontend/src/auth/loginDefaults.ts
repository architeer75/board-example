/**
 * 로그인 화면 'ID 기억하기'
 *
 * - 아이디/비밀번호 기본값은 없다. 사용자가 직접 입력한다.
 * - 'ID 기억하기'를 체크하고 로그인에 성공하면 그 아이디를 브라우저 localStorage 에 저장해
 *   다음에 로그인 화면을 열 때(서버·브라우저를 다시 켜도) 아이디 칸에 채운다.
 *   체크를 풀고 로그인하면 기억한 아이디를 지운다.
 * - localStorage 는 origin(예: localhost:9090 과 127.0.0.1:9090)마다 따로이며,
 *   사생활 보호 모드 등에서 막힐 수 있으므로 실패해도 무시한다.
 */
const REMEMBERED_LOGIN_ID_KEY = 'board.rememberedLoginId';

/** 어드민 로그인 화면의 'ID 기억하기' 저장 키 (일반 로그인과 따로 기억한다) */
export const REMEMBERED_ADMIN_LOGIN_ID_KEY = 'board.rememberedAdminLoginId';

/** 기억한 아이디. 없거나 읽을 수 없으면 null */
export function getRememberedLoginId(key: string = REMEMBERED_LOGIN_ID_KEY): string | null {
  try {
    return localStorage.getItem(key) || null;
  } catch {
    return null;
  }
}

/** 로그인 성공 시 호출한다. remember 가 false 면 기억한 아이디를 지운다. */
export function saveRememberedLoginId(loginId: string, remember: boolean, key: string = REMEMBERED_LOGIN_ID_KEY): void {
  try {
    if (remember) {
      localStorage.setItem(key, loginId);
    } else {
      localStorage.removeItem(key);
    }
  } catch {
    // 저장할 수 없는 환경이면 기억하지 않는다.
  }
}
