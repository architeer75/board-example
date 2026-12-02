import axios from 'axios';
import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import type { ReactNode } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { fetchMe, logout as logoutApi } from '../api/authApi';
import { setUnauthorizedHandler, toErrorMessage } from '../api/client';
import type { LoginUser } from '../types/board';
import { ADMIN_BASE, ADMIN_LOGIN_PATH, isAdminPath } from '../utils/area';

/** 로그인 화면으로 보낼 때 넘기는 값 */
export interface LoginRedirectState {
  /** 로그인 화면에 보여 줄 안내 (예: 세션이 만료되었습니다.) */
  message?: string;
  /** 로그인 후 돌아갈 경로 */
  from?: string;
  /** 아이디 칸에 채울 값 (회원 가입 직후) */
  userId?: string;
}

interface AuthContextValue {
  /** undefined: 세션 확인 중, null: 로그인 안 됨 */
  user: LoginUser | null | undefined;
  /** 앱 시작 시 세션 확인 결과 안내 (만료된 세션 쿠키가 있었던 경우) */
  notice: string;
  setUser: (user: LoginUser | null) => void;
  logout: () => Promise<void>;
  /** 화면 이동 없이 로그인 세션을 없앤다. (회원 가입 전, 서버 세션이 없어도 성공) */
  resetSession: () => Promise<void>;
  /** 로그인 사용자가 관리자(USER_ROLE = ADMIN)인지. 화면 표시용이며 최종 판단은 서버(403 ADMIN_ONLY)가 한다. */
  isAdmin: boolean;
  /**
   * 관리자가 어드민(/admin) 화면에서 작업 중인지. 다른 사람의 글·댓글 수정·삭제처럼 관리자 권한을 쓰는 버튼은
   * 어드민 화면에서만 보여 준다. 일반 게시판에서는 관리자도 일반 사용자와 같은 화면을 본다.
   */
  adminMode: boolean;
  /** 작성자 본인이거나 어드민 화면의 관리자이면 수정·삭제할 수 있다. (최종 판단은 서버, 403 NOT_OWNER) */
  canModify: (createdBy: string | undefined) => boolean;
}

/** 관리자 권한 (서버 UserSessionVo.ROLE_ADMIN) */
const ROLE_ADMIN = 'ADMIN';

const AuthContext = createContext<AuthContextValue | null>(null);

/** 현재 해시 경로 (#/posts/3 → /posts/3) */
function currentPath(): string {
  return window.location.hash.replace(/^#/, '') || '/';
}

/** 로그인 화면 주소 : 어드민 화면에서는 관리자 로그인 화면 */
function loginPathFor(path: string): string {
  return isAdminPath(path) ? ADMIN_LOGIN_PATH : '/login';
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const navigate = useNavigate();
  const { pathname } = useLocation();
  const [user, setUser] = useState<LoginUser | null | undefined>(undefined);
  const [notice, setNotice] = useState('');

  // 새로고침해도 서버 세션이 살아 있으면 로그인 상태를 이어 간다.
  useEffect(() => {
    let cancelled = false;
    fetchMe()
      .then((me) => {
        if (!cancelled) {
          setUser(me);
        }
      })
      .catch((e: unknown) => {
        if (cancelled) {
          return;
        }
        const code = axios.isAxiosError(e) ? (e.response?.data as { code?: string } | undefined)?.code : undefined;
        setNotice(code === 'SESSION_EXPIRED' ? toErrorMessage(e) : '');
        setUser(null);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  // 사용 중 세션이 만료되면(API 401) 서버 메시지와 함께 로그인 화면으로 보낸다.
  useEffect(() => {
    setUnauthorizedHandler((message) => {
      setUser(null);
      const from = currentPath();
      const loginPath = loginPathFor(from);
      const home = loginPath === ADMIN_LOGIN_PATH ? ADMIN_BASE : '/';
      const state: LoginRedirectState = { message, from: from.startsWith(loginPath) ? home : from };
      navigate(loginPath, { replace: true, state });
    });
    return () => setUnauthorizedHandler(null);
  }, [navigate]);

  const logout = useCallback(async () => {
    try {
      await logoutApi();
    } finally {
      setUser(null);
      setNotice('');
      navigate(loginPathFor(currentPath()), {
        replace: true,
        state: { message: '로그아웃되었습니다.' } satisfies LoginRedirectState,
      });
    }
  }, [navigate]);

  const resetSession = useCallback(async () => {
    try {
      await logoutApi();
    } catch {
      // 서버에 연결할 수 없어도 화면의 로그인 상태는 지운다. (회원 가입 API 도 세션을 없앤다)
    } finally {
      setUser(null);
      setNotice('');
    }
  }, []);

  const isAdmin = user?.userRole === ROLE_ADMIN;
  const adminMode = isAdmin && isAdminPath(pathname);

  const canModify = useCallback(
    // 사용자 ID 는 서버에서 대소문자를 구분하지 않는다.
    (createdBy: string | undefined) =>
      !!user && (adminMode || user.userId.toLowerCase() === createdBy?.toLowerCase()),
    [user, adminMode],
  );

  const value = useMemo(
    () => ({ user, notice, setUser, logout, resetSession, isAdmin, adminMode, canModify }),
    [user, notice, logout, resetSession, isAdmin, adminMode, canModify],
  );
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const value = useContext(AuthContext);
  if (!value) {
    throw new Error('AuthProvider 안에서만 쓸 수 있습니다.');
  }
  return value;
}
