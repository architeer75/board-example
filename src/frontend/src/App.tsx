import type { ReactElement } from 'react';
import { HashRouter, Link, Navigate, Outlet, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from './auth/AuthContext';
import RequireAdmin from './auth/RequireAdmin';
import RequireAuth from './auth/RequireAuth';
import AdminLayout from './components/admin/AdminLayout';
import GlobalLoading from './components/GlobalLoading';
import ThemeToggle from './components/ThemeToggle';
import LoginPage from './pages/LoginPage';
import MyInfoPage from './pages/MyInfoPage';
import PostDetailPage from './pages/PostDetailPage';
import PostFormPage from './pages/PostFormPage';
import PostListPage from './pages/PostListPage';
import SecretPostPage from './pages/SecretPostPage';
import SignupPage from './pages/SignupPage';
import UserDetailPage from './pages/UserDetailPage';
import AdminLoginPage from './pages/admin/AdminLoginPage';
import AdminPostListPage from './pages/admin/AdminPostListPage';
import AdminUserDetailPage from './pages/admin/AdminUserDetailPage';
import AdminUserListPage from './pages/admin/AdminUserListPage';
import logoImg from './assets/images/logo.svg';
import logoutImg from './assets/images/logout.svg';
import { ADMIN_BASE } from './utils/area';

function SiteHeader() {
  const { user, isAdmin, logout } = useAuth();
  return (
    <header className="site-header">
      <div className="container header-row">
        <Link to="/" className="site-title">
          <img src={logoImg} alt="샘플 게시판" width={132} height={28} />
        </Link>
        {/* 오른쪽 : 로그인 사용자 영역(로그인했을 때만) + 화면 모드 스위치(항상, 맨 오른쪽) */}
        <div className="header-actions">
          {user && (
            <div className="header-user">
              <Link to="/my-info" className="header-user-link" title="개인정보 수정">
                <strong>{user.userName}</strong>님 ({user.userId})
              </Link>
              {isAdmin && (
                <Link to={ADMIN_BASE} className="btn small header-logout" title="어드민(관리자 화면)으로 가기">
                  관리자
                </Link>
              )}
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

/** 일반 사용자 게시판 화면 틀 : 머리글 + 가운데 상자 */
function SiteLayout() {
  return (
    <>
      <SiteHeader />
      <main className="container">
        <Outlet />
      </main>
    </>
  );
}

/** 로그인(/login), 회원 가입(/signup) 화면을 뺀 모든 화면은 로그인 세션이 있어야 한다. */
const guard = (page: ReactElement) => <RequireAuth>{page}</RequireAuth>;

/**
 * 화면(라우트)을 추가하면 screens.ts 의 화면 ID 목록도 함께 추가한다.
 *  - 일반 사용자 게시판 : /, /posts/..., /users/:userId, /my-info(개인정보 수정, 머리글의 'OOO님 (아이디)' 링크)
 *  - 어드민(관리자만)   : /admin/login, /admin/posts/..., /admin/users/... (왼쪽 메뉴 AdminLayout)
 *    게시글 상세·글쓰기·글 수정은 일반 게시판과 같은 화면을 쓰고 어드민 주소로 이동한다. (utils/area.ts)
 */
export default function App() {
  return (
    <HashRouter>
      <AuthProvider>
        <Routes>
          <Route path="/admin/login" element={<AdminLoginPage />} />
          <Route
            path="/admin"
            element={
              <RequireAdmin>
                <AdminLayout />
              </RequireAdmin>
            }
          >
            <Route index element={<Navigate to="posts" replace />} />
            <Route path="posts" element={<AdminPostListPage />} />
            <Route path="posts/new" element={<PostFormPage />} />
            <Route path="posts/:postId" element={<PostDetailPage />} />
            <Route path="posts/:postId/edit" element={<PostFormPage />} />
            <Route path="posts/:postId/reply" element={<PostFormPage />} />
            <Route path="posts/:postId/secret" element={<SecretPostPage />} />
            <Route path="users" element={<AdminUserListPage />} />
            <Route path="users/:userId" element={<AdminUserDetailPage />} />
            <Route path="*" element={<p className="notice">없는 메뉴입니다. 왼쪽 메뉴에서 골라 주세요.</p>} />
          </Route>

          <Route element={<SiteLayout />}>
            <Route path="/login" element={<LoginPage />} />
            <Route path="/signup" element={<SignupPage />} />
            <Route path="/" element={guard(<PostListPage />)} />
            <Route path="/posts/new" element={guard(<PostFormPage />)} />
            <Route path="/posts/:postId" element={guard(<PostDetailPage />)} />
            <Route path="/posts/:postId/edit" element={guard(<PostFormPage />)} />
            <Route path="/posts/:postId/reply" element={guard(<PostFormPage />)} />
            <Route path="/posts/:postId/secret" element={guard(<SecretPostPage />)} />
            <Route path="/users/:userId" element={guard(<UserDetailPage />)} />
            <Route path="/my-info" element={guard(<MyInfoPage />)} />
            <Route
              path="*"
              element={guard(
                <p className="notice">
                  페이지를 찾을 수 없습니다. <Link to="/">목록으로 돌아가기</Link>
                </p>,
              )}
            />
          </Route>
        </Routes>
        {/* API 요청 중 화면 가운데 로딩 표시 (일반 게시판·어드민 공통) */}
        <GlobalLoading />
      </AuthProvider>
    </HashRouter>
  );
}
