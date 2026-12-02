import { useState } from 'react';
import type { FormEvent } from 'react';
import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import { adminLogin } from '../../api/authApi';
import { toErrorMessage } from '../../api/client';
import type { LoginRedirectState } from '../../auth/AuthContext';
import { useAuth } from '../../auth/AuthContext';
import {
  getRememberedLoginId,
  REMEMBERED_ADMIN_LOGIN_ID_KEY,
  saveRememberedLoginId,
} from '../../auth/loginDefaults';
import AdminHeader from '../../components/admin/AdminHeader';
import { ADMIN_BASE, isAdminPath } from '../../utils/area';

/**
 * [어드민] 관리자 로그인 화면 (/admin/login)
 * - 관리자(USER_ROLE = ADMIN)만 로그인할 수 있다. 일반 사용자는 서버가 403 ADMIN_ONLY 로 거절하고 세션을 만들지 않는다.
 * - 로그인하면 원래 가려던 어드민 화면(state.from)으로, 없으면 어드민 첫 화면(게시글 관리)으로 간다.
 * - 'ID 기억하기'는 일반 로그인 화면과 따로 기억한다.
 * - 로그인 세션은 일반 게시판과 같은 하나다. 관리자로 로그인하면 일반 게시판도 그 계정으로 쓴다.
 * - 자동 로그인(로그인 상태 유지)으로 들어온 관리자도 여기서 비밀번호를 다시 입력해야 어드민을 쓸 수 있다.
 *   관리자 로그인은 자동 로그인 쿠키를 발급하지 않는다.
 */
export default function AdminLoginPage() {
  const { user, isAdmin, setUser } = useAuth();
  const navigate = useNavigate();
  const redirect = (useLocation().state as LoginRedirectState | null) ?? {};
  // 어드민 밖의 주소로는 보내지 않는다.
  const from = redirect.from && isAdminPath(redirect.from) ? redirect.from : ADMIN_BASE;

  // 자동 로그인한 관리자가 다시 확인하는 경우 그 아이디를 채운다.
  const [userId, setUserId] = useState(
    () => (user?.autoLogin && isAdmin ? user.userId : null) ?? getRememberedLoginId(REMEMBERED_ADMIN_LOGIN_ID_KEY) ?? '',
  );
  const [password, setPassword] = useState('');
  const [rememberId, setRememberId] = useState(true);
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  // 이미 관리자로 로그인했으면(자동 로그인 세션 제외) 바로 어드민 화면으로 보낸다.
  if (user && isAdmin && !user.autoLogin) {
    return <Navigate to={from} replace />;
  }

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (!userId.trim() || !password) {
      setError('아이디와 비밀번호를 입력해 주세요.');
      return;
    }
    setSubmitting(true);
    setError('');
    try {
      const me = await adminLogin(userId.trim(), password);
      saveRememberedLoginId(userId.trim(), rememberId, REMEMBERED_ADMIN_LOGIN_ID_KEY);
      setUser(me);
      navigate(from, { replace: true });
    } catch (err) {
      setError(toErrorMessage(err));
      setPassword('');
      setSubmitting(false);
    }
  };

  return (
    <div className="admin-shell">
      <AdminHeader />
      <main className="container admin-login-main">
        <form className="login-form" onSubmit={handleSubmit}>
          <h1>관리자 로그인</h1>

          {redirect.message && !error && (
            <p className="login-notice" role="status">
              {redirect.message}
            </p>
          )}
          {user && !isAdmin && !redirect.message && !error && (
            <p className="login-notice" role="status">
              일반 사용자({user.userId})로 로그인되어 있습니다. 관리자 계정으로 로그인해 주세요.
            </p>
          )}

          <label>
            아이디
            <input
              type="text"
              value={userId}
              onChange={(e) => setUserId(e.target.value)}
              maxLength={30}
              autoComplete="username"
              autoFocus={!userId}
            />
          </label>
          <label>
            비밀번호
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              maxLength={100}
              autoComplete="current-password"
              autoFocus={!!userId}
            />
          </label>
          <label className="login-remember">
            <input type="checkbox" checked={rememberId} onChange={(e) => setRememberId(e.target.checked)} />
            ID 기억하기
          </label>

          {error && (
            <p className="form-error" role="alert">
              {error}
            </p>
          )}

          <div className="login-actions">
            <button type="submit" className="btn primary login-submit" disabled={submitting}>
              {submitting ? '로그인 중…' : '로그인'}
            </button>
          </div>
        </form>
      </main>
    </div>
  );
}
