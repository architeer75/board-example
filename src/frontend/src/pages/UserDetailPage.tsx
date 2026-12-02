import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { toErrorMessage } from '../api/client';
import { fetchUser } from '../api/userApi';
import EmailLink from '../components/EmailLink';
import UserPhoto from '../components/UserPhoto';
import { USER_ROLE_LABELS, USER_STATUS_LABELS } from '../types/board';
import type { UserInfo } from '../types/board';
import { userPhotoUrl } from '../utils/photo';

/** 회원 정보 조회 화면 (게시글 목록의 작성자 링크). 로그인한 사용자는 다른 회원의 사진도 볼 수 있다. */
export default function UserDetailPage() {
  const { userId } = useParams();
  const navigate = useNavigate();
  const [user, setUser] = useState<UserInfo | null>(null);
  const [error, setError] = useState('');

  useEffect(() => {
    const id = userId?.trim() ?? '';
    if (!id) {
      setError('잘못된 회원 ID 입니다.');
      return;
    }
    let cancelled = false;
    setUser(null);
    setError('');
    fetchUser(id)
      .then((data) => {
        if (!cancelled) {
          setUser(data);
        }
      })
      .catch((e: unknown) => {
        if (!cancelled) {
          setError(toErrorMessage(e));
        }
      });
    return () => {
      cancelled = true;
    };
  }, [userId]);

  return (
    <section className="user-detail">
      <h1>회원 정보</h1>

      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}
      {!error && !user && <p className="muted">회원 정보를 불러오는 중입니다.</p>}

      {user && (
        <dl className="user-info">
          <dt>사진</dt>
          <dd>
            <UserPhoto src={userPhotoUrl(user.userId, user.photoVersion)} alt={`${user.userName} 사진`} />
          </dd>
          <dt>사용자 이름</dt>
          <dd>{user.userName}</dd>
          <dt>이메일</dt>
          <dd>
            <EmailLink email={user.email} />
          </dd>
          <dt>주소</dt>
          <dd>
            {user.address ? (
              <>
                {user.zipcode && <span className="muted">({user.zipcode}) </span>}
                {user.address}
                {user.addressDetail && ` ${user.addressDetail}`}
                {user.addressMasked && (
                  <span className="field-help user-address-note">상세 주소는 본인과 관리자만 볼 수 있습니다.</span>
                )}
              </>
            ) : (
              '-'
            )}
          </dd>
          <dt>권한</dt>
          <dd>{USER_ROLE_LABELS[user.userRole] ?? user.userRole}</dd>
          <dt>상태</dt>
          <dd>{USER_STATUS_LABELS[user.userStatus] ?? user.userStatus}</dd>
          <dt>가입일</dt>
          <dd>{user.createdAt}</dd>
        </dl>
      )}

      <div className="login-actions">
        <button type="button" className="btn" onClick={() => navigate(-1)}>
          이전 화면
        </button>
        <Link to="/" className="btn">
          목록
        </Link>
      </div>
    </section>
  );
}
