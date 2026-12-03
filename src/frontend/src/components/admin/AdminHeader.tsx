import { Link } from 'react-router-dom';
import { useAuth } from '../../auth/AuthContext';
import logoImg from '../../assets/images/logo.svg';
import logoutImg from '../../assets/images/logout.svg';
import { ADMIN_BASE } from '../../utils/area';
import ThemeToggle from '../ThemeToggle';

/** 어드민 머리글 : 로고(어드민 첫 화면), 관리자 표시, 게시판 바로 가기, 로그아웃 */
export default function AdminHeader() {
  const { user, isAdmin, logout } = useAuth();
  return (
    <header className="site-header admin-header">
      <div className="admin-header-row header-row">
        <Link to={ADMIN_BASE} className="site-title admin-title">
          <img src={logoImg} alt="샘플 게시판" width={132} height={28} />
          <span className="admin-badge">관리자</span>
        </Link>
        <div className="header-actions">
          {user && isAdmin && (
            <div className="header-user">
              <span>
                <strong>{user.userName}</strong>님 ({user.userId})
              </span>
              <Link to="/" className="btn small header-logout" title="일반 사용자 게시판으로 가기">
                게시판
              </Link>
              <button
                type="button"
                className="btn small icon-only header-logout"
                onClick={() => void logout()}
                title="로그아웃"
              >
                <img src={logoutImg} alt="로그아웃" className="icon" />
              </button>
            </div>
          )}
          <ThemeToggle />
        </div>
      </div>
    </header>
  );
}
