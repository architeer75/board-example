import { useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { Link, useLocation, useSearchParams } from 'react-router-dom';
import { fetchAdminUsers } from '../../api/adminApi';
import type { AdminUserSearchParams } from '../../api/adminApi';
import { toErrorMessage } from '../../api/client';
import UserStatusBadge from '../../components/admin/UserStatusBadge';
import EmailLink from '../../components/EmailLink';
import ListToolbar from '../../components/ListToolbar';
import ColumnResizer from '../../components/ColumnResizer';
import Pagination from '../../components/Pagination';
import SortIcon from '../../components/SortIcon';
import { USER_ROLE_LABELS, USER_STATUS_LABELS } from '../../types/board';
import type { AdminUser, AdminUserSortKey, Paging, SortOrder, UserRole, UserStatus } from '../../types/board';
import { boardPaths } from '../../utils/area';
import { ADMIN_USER_COLUMN_WIDTHS_KEY } from '../../utils/columnWidths';
import { formatDateTime, formatListDate } from '../../utils/format';
import { useResizableColumns } from '../../utils/useResizableColumns';

/**
 * 페이지당 표시 개수 선택지. 첫 번째 값이 기본값이며 URL 에는 기본값이 아닐 때만 남긴다.
 * 기본값은 백엔드 AdminSearchVo.size 의 기본값(15)과, 최댓값은 @Max(100) 과 같아야 한다.
 */
const PAGE_SIZE_OPTIONS = [15, 30, 50, 100] as const;
const DEFAULT_PAGE_SIZE = PAGE_SIZE_OPTIONS[0];

const ROLES: UserRole[] = ['USER', 'ADMIN'];
const STATUSES: UserStatus[] = ['ACTIVE', 'LOCKED', 'WITHDRAWN'];

const paths = boardPaths(true);

/**
 * 목록 표의 열. 헤더를 누르면 그 열 오름차순, 다시 누르면 내림차순으로 정렬한다. (게시글 관리와 같은 방식)
 * 기본 정렬은 가입일 내림차순이며 URL 에는 기본값이 아닐 때만 남긴다. (서버 AdminSearchVo.DEFAULT_SORT / DEFAULT_ORDER)
 * width 는 기본 열 너비(px)이고, 헤더 경계선을 끌어 바꿀 수 있다. 이메일 열은 너비를 정하지 않고 남는 폭을 모두 쓴다. (FLEX_COLUMN)
 */
const USER_COLUMNS: { key: AdminUserSortKey; label: string; width?: number; num?: boolean; title?: string }[] = [
  { key: 'userId', label: '아이디', width: 170 },
  { key: 'userName', label: '사용자 이름', width: 140 },
  { key: 'email', label: '이메일' },
  { key: 'userRole', label: '권한', width: 100 },
  { key: 'userStatus', label: '상태', width: 80 },
  { key: 'loginFailCnt', label: '로그인 실패', width: 100, num: true, title: '연속 로그인 실패 횟수' },
  { key: 'postCnt', label: '게시글', width: 80, num: true },
  { key: 'lastLoginAt', label: '마지막 로그인', width: 130 },
  { key: 'createdAt', label: '가입일', width: 100 },
];

/** 열 너비 조절 : 이메일 열이 남는 폭을 맡고, 나머지 열은 MIN_COLUMN_WIDTH, 이메일 열은 MIN_EMAIL_WIDTH 보다 좁아지지 않는다. */
const FLEX_COLUMN: AdminUserSortKey = 'email';
const MIN_COLUMN_WIDTH = 56;
const MIN_EMAIL_WIDTH = 160;
const DEFAULT_SORT: AdminUserSortKey = 'createdAt';
const DEFAULT_ORDER: SortOrder = 'desc';

const parseSort = (value: string | null): AdminUserSortKey =>
  USER_COLUMNS.some((c) => c.key === value) ? (value as AdminUserSortKey) : DEFAULT_SORT;

const parseOrder = (value: string | null): SortOrder => (value === 'asc' || value === 'desc' ? value : DEFAULT_ORDER);

const parsePageSize = (value: string | null): number => {
  const n = Number(value);
  return (PAGE_SIZE_OPTIONS as readonly number[]).includes(n) ? n : DEFAULT_PAGE_SIZE;
};

/** 검색 조건 패널의 입력값 (검색 버튼을 눌러야 URL·목록에 반영된다) */
type SearchDraft = Pick<AdminUserSearchParams, 'userRole' | 'userStatus' | 'userId' | 'userName' | 'email'>;

const EMPTY_DRAFT: SearchDraft = { userRole: '', userStatus: '', userId: '', userName: '', email: '' };

const parseOne = <T extends string>(value: string | null, options: readonly T[]): T | '' =>
  options.includes(value as T) ? (value as T) : '';

/** 목록 조건을 URL 쿼리로 만든다. 기본값인 항목은 생략한다. */
const toSearchParams = (q: AdminUserSearchParams): URLSearchParams => {
  const next = new URLSearchParams();
  if (q.page > 1) {
    next.set('page', String(q.page));
  }
  if (q.size !== DEFAULT_PAGE_SIZE) {
    next.set('size', String(q.size));
  }
  for (const key of ['userId', 'userName', 'email'] as const) {
    if (q[key]) {
      next.set(key, q[key]);
    }
  }
  if (q.userRole) {
    next.set('userRole', q.userRole);
  }
  if (q.userStatus) {
    next.set('userStatus', q.userStatus);
  }
  if (q.sort !== DEFAULT_SORT || q.order !== DEFAULT_ORDER) {
    next.set('sort', q.sort);
    next.set('order', q.order);
  }
  return next;
};

/**
 * [어드민] 사용자 관리 목록 (/admin/users)
 * - 위쪽 검색 조건 패널(권한·상태 / 아이디·이름·이메일)에 넣고 '검색'을 누르면 모든 조건을 만족하는 사용자를 찾는다.
 *   조건은 URL 에 남겨 상세 화면에서 돌아와도 유지한다.
 * - 아이디를 누르면 상세 화면에서 권한·상태 변경, 잠금 해제를 한다.
 */
export default function AdminUserListPage() {
  const [params, setParams] = useSearchParams();
  const location = useLocation();

  const current: AdminUserSearchParams = {
    page: Math.max(1, Number(params.get('page')) || 1),
    size: parsePageSize(params.get('size')),
    userId: params.get('userId') ?? '',
    userName: params.get('userName') ?? '',
    email: params.get('email') ?? '',
    userRole: parseOne(params.get('userRole'), ROLES),
    userStatus: parseOne(params.get('userStatus'), STATUSES),
    sort: parseSort(params.get('sort')),
    order: parseOrder(params.get('order')),
  };
  const { page, size, userId, userName, email, userRole, userStatus, sort, order } = current;

  const [draft, setDraft] = useState<SearchDraft>({ userRole, userStatus, userId, userName, email });
  const { tableRef, columnWidth, tableMinWidth, startResize, resizeColumns, resetColumns } = useResizableColumns({
    storageKey: ADMIN_USER_COLUMN_WIDTHS_KEY,
    columns: USER_COLUMNS,
    flexKey: FLEX_COLUMN,
    minWidth: MIN_COLUMN_WIDTH,
    minFlexWidth: MIN_EMAIL_WIDTH,
  });
  const [result, setResult] = useState<Paging<AdminUser> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    fetchAdminUsers({ page, size, userId, userName, email, userRole, userStatus, sort, order })
      .then((data) => {
        if (!cancelled) {
          setResult(data);
          setError('');
        }
      })
      .catch((e) => {
        if (!cancelled) {
          setError(toErrorMessage(e));
        }
      })
      .finally(() => {
        if (!cancelled) {
          setLoading(false);
        }
      });
    return () => {
      cancelled = true;
    };
  }, [page, size, userId, userName, email, userRole, userStatus, sort, order]);

  // 바꾼 항목만 덮어쓰고 나머지 조건은 유지한다.
  const move = (changes: Partial<AdminUserSearchParams>) => setParams(toSearchParams({ ...current, ...changes }));

  const changeDraft = (field: keyof SearchDraft, value: string) => setDraft((prev) => ({ ...prev, [field]: value }));

  const handleSearch = (e: FormEvent) => {
    e.preventDefault();
    move({
      ...draft,
      page: 1,
      userId: draft.userId.trim(),
      userName: draft.userName.trim(),
      email: draft.email.trim(),
    });
  };

  const resetSearch = () => {
    setDraft(EMPTY_DRAFT);
    setParams(toSearchParams({ ...current, ...EMPTY_DRAFT, page: 1 }));
  };

  // 헤더를 누르면 그 열 오름차순, 정렬 중인 열을 다시 누르면 방향을 바꾼다. 정렬이 바뀌면 1페이지부터 본다.
  const sortLink = (key: AdminUserSortKey): string => {
    const nextOrder: SortOrder = key === sort && order === 'asc' ? 'desc' : 'asc';
    return `?${toSearchParams({ ...current, page: 1, sort: key, order: nextOrder }).toString()}`;
  };

  const filtered = !!(userId || userName || email || userRole || userStatus);

  return (
    <section>
      <div className="list-head">
        <h1>사용자 관리</h1>
      </div>

      {/* 검색 조건 패널 : 1행 권한·상태, 2행 아이디·이름·이메일, 오른쪽에 검색·초기화 */}
      <form className="search-panel" onSubmit={handleSearch} role="search">
        <div className="search-panel-fields">
          <label className="search-field">
            <span>권한</span>
            <select value={draft.userRole} onChange={(e) => changeDraft('userRole', e.target.value)}>
              <option value="">(전체)</option>
              {ROLES.map((role) => (
                <option key={role} value={role}>
                  {USER_ROLE_LABELS[role]}
                </option>
              ))}
            </select>
          </label>
          <label className="search-field">
            <span>상태</span>
            <select value={draft.userStatus} onChange={(e) => changeDraft('userStatus', e.target.value)}>
              <option value="">(전체)</option>
              {STATUSES.map((status) => (
                <option key={status} value={status}>
                  {USER_STATUS_LABELS[status]}
                </option>
              ))}
            </select>
          </label>
          <label className="search-field search-field-row-start">
            <span>아이디</span>
            <input
              type="text"
              value={draft.userId}
              onChange={(e) => changeDraft('userId', e.target.value)}
              maxLength={30}
            />
          </label>
          <label className="search-field">
            <span>이름</span>
            <input
              type="text"
              value={draft.userName}
              onChange={(e) => changeDraft('userName', e.target.value)}
              maxLength={50}
            />
          </label>
          <label className="search-field">
            <span>이메일</span>
            <input
              type="text"
              value={draft.email}
              onChange={(e) => changeDraft('email', e.target.value)}
              maxLength={100}
            />
          </label>
        </div>
        <div className="search-panel-actions">
          <button type="submit" className="btn primary">
            검색
          </button>
          <button type="button" className="btn" onClick={resetSearch}>
            초기화
          </button>
        </div>
      </form>

      <ListToolbar total={result?.totalCount} />

      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}

      <div className="admin-table-scroll">
        <table className="admin-table resizable" ref={tableRef} style={{ minWidth: tableMinWidth }}>
          <caption className="sr-only">사용자 목록</caption>
          <thead>
            <tr>
              {USER_COLUMNS.map((col, i) => {
                const active = col.key === sort;
                const width = columnWidth(col);
                const nextCol = USER_COLUMNS[i + 1];
                return (
                  <th
                    key={col.key}
                    data-col={col.key}
                    className={col.num ? 'num' : undefined}
                    style={width ? { width } : undefined}
                    title={col.title}
                    aria-sort={active ? (order === 'asc' ? 'ascending' : 'descending') : undefined}
                  >
                    <Link to={sortLink(col.key)} className={active ? 'sort-link active' : 'sort-link'}>
                      <span className="sort-label">{col.label}</span>
                      {active && <SortIcon order={order} />}
                    </Link>
                    {nextCol && (
                      <ColumnResizer
                        label={`${col.label}·${nextCol.label} 열 경계`}
                        onStart={startResize}
                        onResize={(delta) => resizeColumns(col.key, nextCol.key, delta)}
                        onReset={() => resetColumns(col.key, nextCol.key)}
                      />
                    )}
                  </th>
                );
              })}
            </tr>
          </thead>
          <tbody>
            {result?.content.map((user) => (
              <tr key={user.userId}>
                <td>
                  <Link to={paths.user(user.userId)} state={{ listSearch: location.search }} className="user-link">
                    {user.userId}
                  </Link>
                </td>
                <td>{user.userName}</td>
                <td className="ellipsis">
                  <EmailLink email={user.email} />
                </td>
                <td>{USER_ROLE_LABELS[user.userRole] ?? user.userRole}</td>
                <td>
                  <UserStatusBadge status={user.userStatus} />
                </td>
                <td className={user.loginFailCnt > 0 ? 'num warn' : 'num'}>{user.loginFailCnt}</td>
                <td className="num">{user.postCnt.toLocaleString()}</td>
                <td title={user.lastLoginAt ?? undefined}>{user.lastLoginAt ? formatDateTime(user.lastLoginAt) : '-'}</td>
                <td title={user.createdAt}>{formatListDate(user.createdAt)}</td>
              </tr>
            ))}
            {!loading && result?.content.length === 0 && (
              <tr>
                <td colSpan={9} className="empty">
                  {filtered ? '조건에 맞는 사용자가 없습니다.' : '사용자가 없습니다.'}
                </td>
              </tr>
            )}
            {loading && !result && (
              <tr>
                <td colSpan={9} className="empty">
                  불러오는 중입니다.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>

      <div className="list-footer">
        {result && <Pagination page={result.page} totalPages={result.totalPages} onChange={(p) => move({ page: p })} />}
        <select
          className="page-size"
          value={size}
          onChange={(e) => move({ page: 1, size: Number(e.target.value) })}
          aria-label="페이지당 사용자 수"
        >
          {PAGE_SIZE_OPTIONS.map((n) => (
            <option key={n} value={n}>
              {n}명씩
            </option>
          ))}
        </select>
      </div>
    </section>
  );
}
