import { useState } from 'react';
import type { FormEvent } from 'react';
import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import { login } from '../api/authApi';
import { toErrorMessage } from '../api/client';
import type { LoginRedirectState } from '../auth/AuthContext';
import { useAuth } from '../auth/AuthContext';
import { getRememberedLoginId, saveRememberedLoginId } from '../auth/loginDefaults';
import boardImg from '../assets/images/login-board.svg';

/**
 * 로그인 화면
 * - 로그인하면 원래 가려던 화면(state.from)으로, 없으면 목록으로 간다.
 * - 세션 만료·로그아웃 안내는 state.message 로 받아 보여 준다. (AuthContext)
 * - '로그인 상태 유지'를 고르면 서버가 자동 로그인 쿠키를 내려 준다. 브라우저를 닫거나 세션이 만료돼도
 *   유지 기간(서버 board.auth.remember-me-days, 기본 14일) 동안 다시 로그인하지 않아도 된다. 로그아웃하면 풀린다.
 * - '관리자 로그인'은 어드민(/#/admin)으로 간다. 로그인하지 않은 상태이므로 RequireAdmin 이 관리자 로그인 화면으로 보낸다.
 */
export default function LoginPage() {
  const { user, setUser, resetSession } = useAuth();
  const navigate = useNavigate();
  const redirect = (useLocation().state as LoginRedirectState | null) ?? {};
  const from = redirect.from || '/';

  // 회원 가입 직후면 가입한 아이디를, 아니면 기억한 아이디를 채운다. (기본값 없음, 비밀번호는 항상 직접 입력)
  const [userId, setUserId] = useState(() => redirect.userId ?? getRememberedLoginId() ?? '');
  const [password, setPassword] = useState('');
  // 처음 쓰는 경우에도 다른 아이디로 로그인하면 기억하도록 기본은 체크한다.
  const [rememberId, setRememberId] = useState(true);
  // 공용 PC 에서 다른 사람이 계정을 쓰지 않도록 기본은 끈다.
  const [rememberMe, setRememberMe] = useState(false);
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [leaving, setLeaving] = useState(false);

  // 이미 로그인한 상태로 로그인 주소에 들어오면 목록으로 보낸다. (회원 가입으로 이동 중에는 제외)
  if (user && !leaving) {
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
      const me = await login(userId.trim(), password, rememberMe);
      saveRememberedLoginId(userId.trim(), rememberId);
      setUser(me);
      navigate(from, { replace: true });
    } catch (err) {
      setError(toErrorMessage(err));
      setPassword('');
      setSubmitting(false);
    }
  };

  // 회원 가입 : 남아 있는 로그인 세션을 먼저 모두 없애고 가입 화면으로 간다.
  const handleSignup = async () => {
    setLeaving(true);
    await resetSession();
    navigate('/signup');
  };

  return (
    <form className="login-form login-page" onSubmit={handleSubmit}>
      <img src={boardImg} alt="게시판" className="login-image" width={400} height={300} />

      {redirect.message && !error && (
        <p className="login-notice" role="status">
          {redirect.message}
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
      <div className="login-options">
        <label className="login-remember">
          <input type="checkbox" checked={rememberId} onChange={(e) => setRememberId(e.target.checked)} />
          ID 기억하기
        </label>
        <label className="login-remember" title="로그아웃하기 전까지 이 브라우저에서 자동으로 로그인합니다.">
          <input type="checkbox" checked={rememberMe} onChange={(e) => setRememberMe(e.target.checked)} />
          로그인 상태 유지
        </label>
      </div>
      {rememberMe && <p className="field-help">공용 PC 에서는 사용하지 마세요. 로그아웃하면 자동 로그인이 풀립니다.</p>}

      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}

      <div className="login-actions">
        <button type="submit" className="btn primary login-submit" disabled={submitting || leaving}>
          {submitting ? '로그인 중…' : '로그인'}
        </button>
        <button
          type="button"
          className="btn login-admin"
          onClick={() => navigate('/admin')}
          disabled={submitting || leaving}
        >
          관리자 로그인
        </button>
        <button
          type="button"
          className="btn login-signup"
          onClick={() => void handleSignup()}
          disabled={submitting || leaving}
        >
          회원 가입
        </button>
      </div>
    </form>
  );
}
