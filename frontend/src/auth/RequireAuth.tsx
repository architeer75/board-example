import type { ReactNode } from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import type { LoginRedirectState } from './AuthContext';
import { useAuth } from './AuthContext';

/** 로그인 세션이 있어야 볼 수 있는 화면. 없으면 로그인 화면으로 보낸다. */
export default function RequireAuth({ children }: { children: ReactNode }) {
  const { user, notice } = useAuth();
  const location = useLocation();

  if (user === undefined) {
    return <p className="muted">로그인 정보를 확인하는 중입니다.</p>;
  }
  if (user === null) {
    const state: LoginRedirectState = {
      message: notice || '로그인이 필요합니다.',
      from: location.pathname + location.search,
    };
    return <Navigate to="/login" replace state={state} />;
  }
  return <>{children}</>;
}
