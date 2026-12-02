import { useCallback, useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom';
import {
  changeAdminUserPhoto,
  fetchAdminUser,
  resetAdminUserPhoto,
  unlockAdminUser,
  updateAdminUser,
} from '../../api/adminApi';
import { toErrorMessage } from '../../api/client';
import { useAuth } from '../../auth/AuthContext';
import UserStatusBadge from '../../components/admin/UserStatusBadge';
import EmailLink from '../../components/EmailLink';
import Modal from '../../components/Modal';
import UserPhotoEditor from '../../components/UserPhotoEditor';
import { USER_ROLE_LABELS, USER_STATUS_LABELS } from '../../types/board';
import type { AdminUser, UserRole, UserStatus } from '../../types/board';
import { formatDateTime } from '../../utils/format';
import { userPhotoUrl } from '../../utils/photo';

const ROLES: UserRole[] = ['USER', 'ADMIN'];
const STATUSES: UserStatus[] = ['ACTIVE', 'LOCKED', 'WITHDRAWN'];

/** 확인 대화 상자 / 결과 안내 */
type Phase =
  | { kind: 'idle' }
  | { kind: 'confirmSave' }
  | { kind: 'confirmUnlock' }
  | { kind: 'working'; message: string }
  | { kind: 'alert'; title: string; message: string };

/**
 * [어드민] 사용자 상세 (/admin/users/:userId)
 * - 권한(일반 사용자 / 관리자)과 상태(정상 / 잠김 / 탈퇴)를 바꾼다. 정상으로 바꾸면 로그인 실패 횟수도 0 으로 돌아간다.
 * - 잠긴 사용자는 '잠금 해제'로 바로 정상으로 돌린다.
 * - 사용자 삭제는 없다. 작성한 글·댓글의 작성자 정보이기도 하므로 지우지 않고, 로그인을 막을 때는 상태를 탈퇴로 바꾼다.
 * - 본인 계정은 권한·상태를 바꿀 수 없다. (서버도 400 ADMIN_SELF_CHANGE_NOT_ALLOWED)
 * - 사진은 바꾸거나 기본 사진으로 되돌릴 수 있다. (본인 계정 포함, 권한·상태 저장과 따로 바로 저장한다)
 * - 바뀐 권한·상태는 그 사용자가 다음에 로그인할 때 반영된다.
 */
export default function AdminUserDetailPage() {
  const { userId = '' } = useParams();
  const navigate = useNavigate();
  const location = useLocation();
  const listSearch = (location.state as { listSearch?: string } | null)?.listSearch ?? '';
  const { user: me } = useAuth();

  const [user, setUser] = useState<AdminUser | null>(null);
  const [role, setRole] = useState<UserRole>('USER');
  const [status, setStatus] = useState<UserStatus>('ACTIVE');
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [phase, setPhase] = useState<Phase>({ kind: 'idle' });
  const close = useCallback(() => setPhase({ kind: 'idle' }), []);
  /** 이 화면에서 사진을 바꾼 횟수 (사진 주소에 붙여 바뀐 사진을 바로 받게 한다) */
  const [photoChanges, setPhotoChanges] = useState(0);

  const show = (data: AdminUser) => {
    setUser(data);
    setRole(data.userRole);
    setStatus(data.userStatus);
  };

  useEffect(() => {
    let cancelled = false;
    setUser(null);
    setError('');
    setNotice('');
    fetchAdminUser(userId)
      .then((data) => {
        if (!cancelled) {
          show(data);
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

  const goList = () => navigate({ pathname: '/admin/users', search: listSearch });

  // 사용자 ID 는 대소문자를 구분하지 않는다.
  const self = !!user && !!me && user.userId.toLowerCase() === me.userId.toLowerCase();
  const changed = !!user && (role !== user.userRole || status !== user.userStatus);

  const run = async (message: string, action: () => Promise<void>) => {
    setPhase({ kind: 'working', message });
    setNotice('');
    try {
      await action();
    } catch (e) {
      setPhase({ kind: 'alert', title: '처리하지 못했습니다', message: toErrorMessage(e) });
    }
  };

  const save = () =>
    run('저장하는 중입니다…', async () => {
      show(await updateAdminUser(userId, { userRole: role, userStatus: status }));
      setNotice('권한·상태를 저장했습니다. 이 사용자가 다음에 로그인할 때 반영됩니다.');
      close();
    });

  const unlock = () =>
    run('잠금을 해제하는 중입니다…', async () => {
      show(await unlockAdminUser(userId));
      setNotice('잠금을 해제했습니다. 이제 로그인할 수 있습니다.');
      close();
    });

  // 사진을 바꾸면 사진 버전·최근 수정만 새 값으로 바꾼다. (고르는 중인 권한·상태는 그대로 둔다)
  const applyPhoto = (updated: AdminUser) => {
    setUser((prev) =>
      prev
        ? { ...prev, photoVersion: updated.photoVersion, updatedAt: updated.updatedAt, updatedBy: updated.updatedBy }
        : updated,
    );
    setPhotoChanges((n) => n + 1);
  };

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (changed) {
      setPhase({ kind: 'confirmSave' });
    }
  };

  return (
    <section className="admin-user-detail">
      <div className="list-head">
        <h1>사용자 상세</h1>
      </div>

      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}
      {!error && !user && <p className="muted">사용자 정보를 불러오는 중입니다.</p>}
      {notice && (
        <p className="login-notice" role="status">
          {notice}
        </p>
      )}

      {user && (
        <>
          <dl className="user-info admin-user-info">
            <dt>사진</dt>
            <dd>
              <UserPhotoEditor
                src={userPhotoUrl(user.userId, user.photoVersion, photoChanges)}
                alt={`${user.userName} 사진`}
                onSave={async (file) => applyPhoto(await changeAdminUserPhoto(user.userId, file))}
                onReset={async () => applyPhoto(await resetAdminUserPhoto(user.userId))}
              />
            </dd>
            <dt>아이디</dt>
            <dd>{user.userId}</dd>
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
                </>
              ) : (
                '-'
              )}
            </dd>
            <dt>권한</dt>
            <dd>{USER_ROLE_LABELS[user.userRole] ?? user.userRole}</dd>
            <dt>상태</dt>
            <dd>
              <UserStatusBadge status={user.userStatus} />
            </dd>
            <dt>로그인 실패</dt>
            <dd>연속 {user.loginFailCnt}회</dd>
            <dt>마지막 로그인</dt>
            <dd>{user.lastLoginAt ?? '-'}</dd>
            <dt>비밀번호 변경</dt>
            <dd>{user.passwordChangedAt ?? '-'}</dd>
            <dt>작성한 글</dt>
            <dd>
              게시글 {user.postCnt.toLocaleString()}건 · 댓글 {user.commentCnt.toLocaleString()}건
              {user.postCnt > 0 && (
                <>
                  {' '}
                  <Link
                    to={{
                      pathname: '/admin/posts',
                      search: `?${new URLSearchParams({ keyword: user.userName, searchType: 'writer' }).toString()}`,
                    }}
                    className="writer-link"
                  >
                    게시글 보기
                  </Link>
                </>
              )}
            </dd>
            <dt>가입일</dt>
            <dd>{user.createdAt}</dd>
            <dt>최근 수정</dt>
            <dd>{user.updatedAt ? `${formatDateTime(user.updatedAt)} (${user.updatedBy ?? '-'})` : '-'}</dd>
          </dl>

          <form className="admin-user-edit" onSubmit={handleSubmit}>
            <div className="admin-user-edit-row">
              <h2>권한·상태 변경</h2>
              <label>
                권한
                <select value={role} onChange={(e) => setRole(e.target.value as UserRole)} disabled={self}>
                  {ROLES.map((r) => (
                    <option key={r} value={r}>
                      {USER_ROLE_LABELS[r]}
                    </option>
                  ))}
                </select>
              </label>
              <label>
                상태
                <select value={status} onChange={(e) => setStatus(e.target.value as UserStatus)} disabled={self}>
                  {STATUSES.map((s) => (
                    <option key={s} value={s}>
                      {USER_STATUS_LABELS[s]}
                    </option>
                  ))}
                </select>
              </label>
              <button type="submit" className="btn primary" disabled={self || !changed}>
                저장
              </button>
            </div>
            {self && <p className="field-help">본인 계정은 권한·상태를 바꿀 수 없습니다.</p>}
          </form>
        </>
      )}

      <div className="post-actions">
        <button type="button" className="btn" onClick={goList}>
          목록
        </button>
        <span className="spacer" />
        {user?.userStatus === 'LOCKED' && (
          <button type="button" className="btn" onClick={() => setPhase({ kind: 'confirmUnlock' })}>
            잠금 해제
          </button>
        )}
      </div>

      {user && phase.kind === 'confirmSave' && (
        <Modal title="권한·상태 변경" onClose={close}>
          <p>
            {user.userId} 사용자를 {USER_ROLE_LABELS[role]} / {USER_STATUS_LABELS[status]}(으)로 바꾸시겠습니까?
          </p>
          <div className="modal-actions">
            <button type="button" className="btn" onClick={close}>
              아니오
            </button>
            <button type="button" className="btn primary" onClick={() => void save()} autoFocus>
              예
            </button>
          </div>
        </Modal>
      )}

      {user && phase.kind === 'confirmUnlock' && (
        <Modal title="잠금 해제" onClose={close}>
          <p>{user.userId} 사용자의 잠금을 해제하고 로그인 실패 횟수를 0 으로 돌리시겠습니까?</p>
          <div className="modal-actions">
            <button type="button" className="btn" onClick={close}>
              아니오
            </button>
            <button type="button" className="btn primary" onClick={() => void unlock()} autoFocus>
              예
            </button>
          </div>
        </Modal>
      )}

      {phase.kind === 'working' && (
        <Modal title="처리 중">
          <p aria-live="polite">{phase.message}</p>
        </Modal>
      )}

      {phase.kind === 'alert' && (
        <Modal title={phase.title} alert onClose={close}>
          <p className="form-error">{phase.message}</p>
          <div className="modal-actions">
            <button type="button" className="btn primary" onClick={close} autoFocus>
              확인
            </button>
          </div>
        </Modal>
      )}

    </section>
  );
}
