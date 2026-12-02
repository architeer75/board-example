import { useState } from 'react';
import type { ChangeEvent, FormEvent } from 'react';
import { useLocation, useNavigate, useParams } from 'react-router-dom';
import { verifySecretPassword } from '../api/boardApi';
import { toErrorMessage } from '../api/client';
import lockImg from '../assets/images/lock.svg';
import { SECRET_PASSWORD_HINT, SECRET_PASSWORD_PATTERN } from '../types/board';
import { useBoardPaths } from '../utils/area';

/**
 * 비밀글 비밀번호 입력 화면 (/posts/:postId/secret)
 * - 다른 사람의 비밀글 상세를 열면 서버가 403 SECRET_POST_LOCKED 를 주고, 상세 화면이 이 화면으로 보낸다.
 * - 비밀번호(숫자 네 자리)를 맞히면 서버가 이 로그인 세션 동안 그 글을 열어 두므로 상세 화면으로 다시 간다.
 * - 맞히지 못하면 내용을 볼 수 없다. '이전 화면' 으로 목록(들어올 때의 검색 조건)으로 돌아간다.
 */
export default function SecretPostPage() {
  const { postId } = useParams();
  const id = Number(postId);
  const navigate = useNavigate();
  const location = useLocation();
  const paths = useBoardPaths();
  const listSearch = (location.state as { listSearch?: string } | null)?.listSearch ?? '';

  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');

  // 숫자 말고는 입력되지 않게 걸러 낸다. (네 자리까지)
  const change = (e: ChangeEvent<HTMLInputElement>) => {
    setPassword(e.target.value.replace(/\D/g, '').slice(0, 4));
    setError('');
  };

  const goBack = () => navigate({ pathname: paths.list, search: listSearch });

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (!SECRET_PASSWORD_PATTERN.test(password)) {
      setError(SECRET_PASSWORD_HINT);
      return;
    }
    setSubmitting(true);
    try {
      await verifySecretPassword(id, password);
      navigate(paths.post(id), { replace: true, state: { listSearch } });
    } catch (err) {
      // 틀리면 SECRET_PASSWORD_MISMATCH 메시지를 보여 주고 다시 입력받는다.
      setError(toErrorMessage(err));
      setPassword('');
      setSubmitting(false);
    }
  };

  return (
    <form className="secret-gate" onSubmit={handleSubmit}>
      <img src={lockImg} alt="" width={56} height={56} className="secret-gate-icon" />
      <h1>비밀글입니다</h1>
      <p className="muted">작성자가 비밀번호를 설정한 글입니다. 비밀번호를 입력해야 내용을 볼 수 있습니다.</p>
      <label className="secret-gate-field">
        비밀번호
        <input
          type="password"
          inputMode="numeric"
          autoComplete="off"
          maxLength={4}
          value={password}
          onChange={change}
          placeholder="숫자 네 자리"
          autoFocus
        />
      </label>
      <span className="field-help">{SECRET_PASSWORD_HINT}</span>
      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}
      <div className="post-actions">
        <button type="button" className="btn" onClick={goBack}>
          이전 화면
        </button>
        <span className="spacer" />
        <button type="submit" className="btn primary" disabled={submitting}>
          확인
        </button>
      </div>
    </form>
  );
}
