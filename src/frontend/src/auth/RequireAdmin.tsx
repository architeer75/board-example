import type { ReactNode } from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import type { LoginRedirectState } from './AuthContext';
import { useAuth } from './AuthContext';
import { ADMIN_LOGIN_PATH } from '../utils/area';

/**
 * 관리자(USER_ROLE = ADMIN)만 볼 수 있는 어드민 화면.
 * 로그인하지 않았거나 일반 사용자로 로그인했으면 관리자 로그인 화면으로 보낸다. (최종 판단은 서버, 403 ADMIN_ONLY)
 * 관리자라도 자동 로그인(로그인 상태 유지)으로 만든 세션이면 비밀번호를 다시 확인하도록 관리자 로그인 화면으로 보낸다.
 * (서버도 403 ADMIN_REAUTH_REQUIRED 로 막는다)
 */
export default function RequireAdmin({ children }: { children: ReactNode }) {
  const { user, notice, isAdmin } = useAuth();
  const location = useLocation();

  if (user === undefined) {
    return <p className="muted admin-checking">로그인 정보를 확인하는 중입니다.</p>;
  }
  if (!isAdmin || user?.autoLogin) {
    let message = notice || '로그인이 필요합니다.';
    if (user?.autoLogin && isAdmin) {
      message = '자동 로그인 상태입니다. 관리자 화면을 쓰려면 비밀번호를 다시 입력해 주세요.';
    } else if (user) {
      message = '관리자 권한이 필요합니다. 관리자 계정으로 로그인해 주세요.';
    }
    const state: LoginRedirectState = {
      message,
      from: location.pathname + location.search,
    };
    return <Navigate to={ADMIN_LOGIN_PATH} replace state={state} />;
  }
  return <>{children}</>;
}
