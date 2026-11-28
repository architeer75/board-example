import { NavLink, Outlet } from 'react-router-dom';
import AdminHeader from './AdminHeader';

/** 왼쪽 메뉴(LNB). 메뉴를 추가하면 App.tsx 의 /admin 하위 라우트와 screens.ts 의 화면 ID 도 함께 추가한다. */
const MENUS: { to: string; label: string }[] = [
  { to: '/admin/posts', label: '게시글 관리' },
  { to: '/admin/users', label: '사용자 관리' },
];

/**
 * 어드민 화면 틀 : 머리글 + 왼쪽 메뉴(LNB) + 오른쪽 내용(선택한 메뉴의 화면, Outlet)
 * 메뉴의 하위 화면(예: /admin/posts/3)에 있어도 해당 메뉴를 선택 상태로 보여 준다.
 * 좁은 화면(스마트폰)에서는 메뉴가 머리글 아래 가로 탭으로 바뀐다. (styles.css)
 */
export default function AdminLayout() {
  return (
    <div className="admin-shell">
      <AdminHeader />
      <div className="admin-body">
        <nav className="admin-lnb" aria-label="관리 메뉴">
          <ul>
            {MENUS.map((menu) => (
              <li key={menu.to}>
                <NavLink to={menu.to} className={({ isActive }) => (isActive ? 'active' : undefined)}>
                  {menu.label}
                </NavLink>
              </li>
            ))}
          </ul>
        </nav>
        <main className="admin-content">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
