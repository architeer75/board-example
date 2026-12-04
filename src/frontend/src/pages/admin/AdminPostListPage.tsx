import { useEffect, useRef, useState } from 'react';
import type { FormEvent } from 'react';
import { Link, useLocation, useSearchParams } from 'react-router-dom';
import { downloadPostsExcel, fetchPinnedPosts, fetchPosts } from '../../api/boardApi';
import { toErrorMessage } from '../../api/client';
import ColumnResizer from '../../components/ColumnResizer';
import ExcelUpload from '../../components/ExcelUpload';
import ListToolbar from '../../components/ListToolbar';
import Pagination from '../../components/Pagination';
import PostBulkDelete from '../../components/PostBulkDelete';
import PostTitleBadges from '../../components/PostTitleBadges';
import SortIcon from '../../components/SortIcon';
import type { Paging, Post, SearchType, SortKey, SortOrder } from '../../types/board';
import excelDownloadImg from '../../assets/images/excel-download.svg';
import pinImg from '../../assets/images/pin.svg';
import lockImg from '../../assets/images/lock.svg';
import replyImg from '../../assets/images/reply.svg';
import searchImg from '../../assets/images/search.svg';
import writeImg from '../../assets/images/write.svg';
import { ADMIN_COLUMN_WIDTHS_KEY, loadColumnWidths, saveColumnWidths } from '../../utils/columnWidths';
import type { ColumnWidths } from '../../utils/columnWidths';
import { boardPaths } from '../../utils/area';
import { formatListDate } from '../../utils/format';

/** 어드민 영역의 게시판 주소 (/admin/posts/...) */
const paths = boardPaths(true);

/**
 * 페이지당 표시 개수 선택지. 첫 번째 값이 기본값이며 URL 에는 기본값이 아닐 때만 남긴다.
 * 기본값은 백엔드 BoardSearchVo.size 의 기본값(15)과, 최댓값은 @Max(100) 과 같아야 한다.
 */
const PAGE_SIZE_OPTIONS = [15, 30, 50, 100] as const;
const DEFAULT_PAGE_SIZE = PAGE_SIZE_OPTIONS[0];

const parsePageSize = (value: string | null): number => {
  const n = Number(value);
  return (PAGE_SIZE_OPTIONS as readonly number[]).includes(n) ? n : DEFAULT_PAGE_SIZE;
};

/**
 * 정렬 가능한 헤더. 기본 정렬은 작성일 내림차순(최신 글 먼저)이며 URL 에는 기본값이 아닐 때만 남긴다.
 * width 는 기본 열 너비(px)다. 제목 열은 너비를 정하지 않고 남는 폭을 모두 쓴다. (FLEX_COLUMN)
 */
const SORT_COLUMNS: { key: SortKey; label: string; className: string; width?: number }[] = [
  { key: 'no', label: '번호', className: 'col-no', width: 64 },
  { key: 'title', label: '제목', className: 'col-title' },
  { key: 'writer', label: '작성자', className: 'col-writer', width: 140 },
  { key: 'createdAt', label: '작성일', className: 'col-date', width: 100 },
  { key: 'viewCnt', label: '조회', className: 'col-views', width: 64 },
];
const DEFAULT_SORT: SortKey = 'createdAt';
const DEFAULT_ORDER: SortOrder = 'desc';

/** 열 너비 조절 : 제목 열이 남는 폭을 맡고, 나머지 열은 MIN_COLUMN_WIDTH 보다, 제목 열은 MIN_TITLE_WIDTH 보다 좁아지지 않는다. */
const FLEX_COLUMN: SortKey = 'title';
const MIN_COLUMN_WIDTH = 56;
const MIN_TITLE_WIDTH = 160;
const CHECK_COLUMN_WIDTH = 40;

const clamp = (value: number, min: number, max: number): number => Math.round(Math.min(Math.max(value, min), max));

const parseSort = (value: string | null): SortKey =>
  SORT_COLUMNS.some((c) => c.key === value) ? (value as SortKey) : DEFAULT_SORT;

const parseOrder = (value: string | null): SortOrder =>
  value === 'asc' || value === 'desc' ? value : DEFAULT_ORDER;

interface ListQuery {
  page: number;
  searchType: SearchType;
  keyword: string;
  size: number;
  sort: SortKey;
  order: SortOrder;
}

/** 목록 조건을 URL 쿼리로 만든다. 기본값인 항목은 생략해 URL 을 짧게 유지한다. */
const toSearchParams = (q: ListQuery): URLSearchParams => {
  const next = new URLSearchParams();
  if (q.page > 1) {
    next.set('page', String(q.page));
  }
  if (q.size !== DEFAULT_PAGE_SIZE) {
    next.set('size', String(q.size));
  }
  if (q.sort !== DEFAULT_SORT || q.order !== DEFAULT_ORDER) {
    next.set('sort', q.sort);
    next.set('order', q.order);
  }
  if (q.keyword) {
    next.set('keyword', q.keyword);
    if (q.searchType) {
      next.set('searchType', q.searchType);
    }
  }
  return next;
};

/** 관리자 일괄 삭제용 체크박스 칸 */
function CheckCell({ post, checked, onToggle }: { post: Post; checked: boolean; onToggle: (postId: number) => void }) {
  return (
    <td className="col-check">
      <input
        type="checkbox"
        checked={checked}
        onChange={() => onToggle(post.postId)}
        aria-label={`${post.title} 선택`}
      />
    </td>
  );
}

/** 목록 행 종류 : 붙박이글, 일반 게시글, 답글 */
type RowKind = 'pinned' | 'normal' | 'reply';

const ROW_CLASS: Record<RowKind, string | undefined> = {
  pinned: 'pinned-row',
  normal: undefined,
  reply: 'reply-row',
};

/**
 * [어드민] 게시글 관리 (/admin/posts)
 * - 일반 게시판 목록(PostListPage)과 같은 목록·검색·정렬·열 너비 조절에 관리자 기능을 더한다.
 *   엑셀 업로드(양식 다운로드 포함), 엑셀 다운로드, 체크박스로 여러 건 삭제
 * - 제목을 누르면 어드민 게시글 상세(/admin/posts/:postId)로 간다. 다른 사람의 글·댓글도 수정·삭제할 수 있다.
 * - 작성자를 누르면 사용자 관리 상세(/admin/users/:userId)로 간다.
 * 관리자만 들어올 수 있으며(RequireAdmin), 서버도 관리자가 아니면 403 ADMIN_ONLY 로 막는다.
 */
export default function AdminPostListPage() {
  const [params, setParams] = useSearchParams();
  const location = useLocation();

  const page = Math.max(1, Number(params.get('page')) || 1);
  const searchType = (params.get('searchType') ?? '') as SearchType;
  const keyword = params.get('keyword') ?? '';
  const size = parsePageSize(params.get('size'));
  const sort = parseSort(params.get('sort'));
  const order = parseOrder(params.get('order'));

  const [typeInput, setTypeInput] = useState<SearchType>(searchType);
  const [keywordInput, setKeywordInput] = useState(keyword);
  const [result, setResult] = useState<Paging<Post> | null>(null);
  // 붙박이글은 일반 목록·건수에서 빠지며, 검색·정렬·페이지와 무관하게 항상 맨 위에 보여 준다.
  const [pinnedPosts, setPinnedPosts] = useState<Post[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [downloading, setDownloading] = useState(false);
  // 엑셀 업로드·일괄 삭제로 글이 바뀌면 같은 조건으로 목록을 다시 불러온다.
  const [reloadKey, setReloadKey] = useState(0);
  // 체크한 게시글 ID (관리자 일괄 삭제). 목록을 새로 불러오면(페이지·검색·정렬 변경 포함) 비운다.
  const [selected, setSelected] = useState<Set<number>>(() => new Set());
  // 사용자가 바꾼 열 너비(px). 없는 열은 SORT_COLUMNS 의 기본 너비를 쓴다.
  const [colWidths, setColWidths] = useState<ColumnWidths>(() => loadColumnWidths(ADMIN_COLUMN_WIDTHS_KEY));
  const tableRef = useRef<HTMLTableElement>(null);
  // 끌기를 시작할 때 잰 열 너비. 끄는 동안에는 이 값에 움직인 거리를 더해 계산한다.
  const resizeBase = useRef<Record<string, number>>({});

  useEffect(() => saveColumnWidths(colWidths, ADMIN_COLUMN_WIDTHS_KEY), [colWidths]);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    Promise.all([fetchPosts({ page, size, searchType, keyword, sort, order }), fetchPinnedPosts()])
      .then(([data, pinned]) => {
        if (!cancelled) {
          setResult(data);
          setPinnedPosts(pinned);
          setSelected(new Set());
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
  }, [page, size, searchType, keyword, sort, order, reloadKey]);

  const current: ListQuery = { page, searchType, keyword, size, sort, order };

  // 화면에 보이는 글(붙박이글 + 현재 페이지)이 체크 대상이다.
  // 헤더 체크박스는 화면에 보이는 붙박이글(과 그 답글)·현재 페이지의 원글·답글 행을 모두 고른다.
  const visibleIds = [...pinnedPosts, ...(result?.content ?? [])].flatMap((p) => [
    p.postId,
    ...(p.replies ?? []).map((reply) => reply.postId),
  ]);
  const allChecked = visibleIds.length > 0 && visibleIds.every((id) => selected.has(id));
  const someChecked = !allChecked && visibleIds.some((id) => selected.has(id));
  const colCount = SORT_COLUMNS.length + 1;

  const columnWidth = (col: (typeof SORT_COLUMNS)[number]): number | undefined =>
    col.key === FLEX_COLUMN ? undefined : (colWidths[col.key] ?? col.width);
  // 좁은 화면에서도 제목 열이 MIN_TITLE_WIDTH 를 지키도록 표의 최소 폭을 잡는다. (넘치면 표만 가로 스크롤)
  const tableMinWidth =
    SORT_COLUMNS.reduce((sum, col) => sum + (columnWidth(col) ?? MIN_TITLE_WIDTH), 0) + CHECK_COLUMN_WIDTH;

  const startResize = () => {
    const base: Record<string, number> = {};
    tableRef.current?.querySelectorAll<HTMLElement>('th[data-col]').forEach((th) => {
      base[th.dataset.col as string] = th.getBoundingClientRect().width;
    });
    resizeBase.current = base;
  };

  // 경계선 왼쪽·오른쪽 열 너비를 함께 바꿔 표 전체 폭은 그대로 둔다. 한쪽이 제목 열이면 다른 쪽만 바꾸고 제목 열이 남는 폭을 맡는다.
  const resizeColumns = (left: SortKey, right: SortKey, delta: number) => {
    const base = resizeBase.current;
    const titleRoom = Math.max(0, base[FLEX_COLUMN] - MIN_TITLE_WIDTH);
    let next: ColumnWidths;
    if (right === FLEX_COLUMN) {
      next = { [left]: clamp(base[left] + delta, MIN_COLUMN_WIDTH, base[left] + titleRoom) };
    } else if (left === FLEX_COLUMN) {
      next = { [right]: clamp(base[right] - delta, MIN_COLUMN_WIDTH, base[right] + titleRoom) };
    } else {
      const pair = base[left] + base[right];
      const leftWidth = clamp(base[left] + delta, MIN_COLUMN_WIDTH, pair - MIN_COLUMN_WIDTH);
      next = { [left]: leftWidth, [right]: Math.round(pair - leftWidth) };
    }
    setColWidths((prev) => ({ ...prev, ...next }));
  };

  const resetColumns = (left: SortKey, right: SortKey) =>
    setColWidths((prev) => {
      const next = { ...prev };
      delete next[left];
      delete next[right];
      return next;
    });

  const toggleAll = () => setSelected(allChecked ? new Set() : new Set(visibleIds));
  const toggleOne = (postId: number) =>
    setSelected((prev) => {
      const next = new Set(prev);
      if (!next.delete(postId)) {
        next.add(postId);
      }
      return next;
    });

  // 페이지/개수/정렬/검색 중 바꾼 항목만 덮어쓰고 나머지 조건은 유지한다.
  const move = (changes: Partial<ListQuery>) => {
    setParams(toSearchParams({ ...current, ...changes }));
  };

  // 같은 헤더를 다시 누르면 방향만 뒤집고, 다른 헤더는 오름차순부터 시작한다. 정렬이 바뀌면 1 페이지로 간다.
  const sortLink = (key: SortKey): string => {
    const nextOrder: SortOrder = key === sort && order === 'asc' ? 'desc' : 'asc';
    return `?${toSearchParams({ ...current, page: 1, sort: key, order: nextOrder }).toString()}`;
  };

  const handleSearch = (e: FormEvent) => {
    e.preventDefault();
    move({ page: 1, searchType: typeInput, keyword: keywordInput.trim() });
  };

  // 개수를 바꾸면 현재 적용된 검색 조건은 유지한 채 1 페이지로 이동한다.
  const changePageSize = (nextSize: number) => {
    move({ page: 1, size: nextSize });
  };

  // 현재 적용된 검색 조건·정렬(검색창에 입력만 하고 검색하지 않은 값은 제외)로 전체를 내려받는다.
  const downloadExcel = async () => {
    setDownloading(true);
    try {
      await downloadPostsExcel({ searchType, keyword, sort, order });
      setError('');
    } catch (e) {
      setError(toErrorMessage(e));
    } finally {
      setDownloading(false);
    }
  };

  // 마지막 페이지의 글을 모두 지워 빈 페이지가 되면 남은 마지막 페이지로 옮긴다.
  useEffect(() => {
    if (result && result.content.length === 0 && result.totalPages > 0 && page > result.totalPages) {
      setParams(toSearchParams({ page: result.totalPages, searchType, keyword, size, sort, order }));
    }
  }, [result, page, searchType, keyword, size, sort, order, setParams]);

  const resetSearch = () => {
    setTypeInput('');
    setKeywordInput('');
    move({ page: 1, searchType: '', keyword: '' });
  };


  /**
   * 게시글 한 행. kind 가 reply(답글)이면 번호 없이 제목을 들여 쓰고 앞에 꺾쇠 아이콘(reply.svg)을 둔다.
   * 비밀글은 제목 앞에 자물쇠 아이콘(lock.svg)을 둔다. 제목은 누구에게나 보이고 본문을 열 때 비밀번호를 묻는다.
   * 답글은 서버가 원글의 replies 에 담아 보내며 페이지·총 건수·번호에 들어가지 않는다.
   */
  const renderRow = (post: Post, kind: RowKind, continued = false) => (
    <tr key={`${kind}-${post.postId}`} className={ROW_CLASS[kind]}>
        <CheckCell post={post} checked={selected.has(post.postId)} onToggle={toggleOne} />
      <td className="col-no">
        {kind === 'pinned' && (
          <img src={pinImg} alt="공지" title="공지" className="pin-badge" width={22} height={22} />
        )}
        {kind === 'normal' && post.rowNo}
      </td>
      <td className="col-title">
        {kind === 'reply' && (
          <img src={replyImg} alt="답글" title="답글" className="reply-icon" width={14} height={14} />
        )}
        {post.secret && (
          <img src={lockImg} alt="비밀글" title="비밀글" className="secret-icon" width={16} height={16} />
        )}
        <Link to={paths.post(post.postId)} state={{ listSearch: location.search }}>
          {post.title}
        </Link>
        <PostTitleBadges post={post} />
        {continued && <span className="reply-continued">앞 페이지 글의 답글</span>}
      </td>
      <td className="col-writer">
        <Link to={paths.user(post.createdBy)} className="writer-link" title="사용자 관리에서 보기">
          {post.writer}
        </Link>
        {/* 휴대폰 세로 화면에서만 보인다. 작성자(작성일) 를 한 덩어리로 줄바꿈하기 위해 같은 칸에 둔다. */}
        <span className="writer-date">{formatListDate(post.createdAt)}</span>
      </td>
      <td className="col-date">{formatListDate(post.createdAt)}</td>
      <td className="col-views">{post.viewCnt.toLocaleString()}</td>
    </tr>
  );

  /** 원글 행 바로 아래에 그 답글 행들을 붙인다. (붙박이글 : 서버가 replies 에 담아 보낸다) */
  const withReplies = (posts: Post[], kind: RowKind) =>
    posts.flatMap((post) => [renderRow(post, kind), ...(post.replies ?? []).map((reply) => renderRow(reply, 'reply'))]);

  /**
   * 일반 목록 한 페이지 : 서버가 원글 바로 아래에 답글 행(parentPostId 있음)을 펼쳐 원글 + 답글 합계로 잘라 보낸다.
   * 페이지 경계에서 원글과 답글이 나뉠 수 있으므로, 원글이 앞 페이지에 있는 답글은 그 사실을 함께 적는다.
   */
  const pageRows = (rows: Post[]) => {
    const rootIds = new Set(rows.filter((row) => row.parentPostId === null).map((row) => row.postId));
    return rows.map((row) =>
      row.parentPostId === null ? renderRow(row, 'normal') : renderRow(row, 'reply', !rootIds.has(row.parentPostId)),
    );
  };

  return (
    <section>
      <div className="list-head">
        <h1>게시글 관리</h1>
      </div>

      <ListToolbar total={result?.totalCount}>
        <ExcelUpload onUploaded={() => setReloadKey((k) => k + 1)} />
        <button type="button" className="btn with-icon" onClick={downloadExcel} disabled={downloading}>
          <img src={excelDownloadImg} alt="" className="icon" />
          {downloading ? '다운로드 중…' : '엑셀 다운로드'}
        </button>
        <Link to={paths.newPost} className="btn primary with-icon">
          <img src={writeImg} alt="" className="icon" />
          글쓰기
        </Link>
        <PostBulkDelete selectedIds={[...selected]} onDeleted={() => setReloadKey((k) => k + 1)} />
      </ListToolbar>

      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}

      <div className="table-scroll">
        <table className="post-table" ref={tableRef} style={{ minWidth: tableMinWidth }}>
          <caption className="sr-only">게시글 목록</caption>
          <thead>
            <tr>
              <th className="col-check" style={{ width: CHECK_COLUMN_WIDTH }}>
                <input
                  type="checkbox"
                  checked={allChecked}
                  ref={(el) => {
                    if (el) {
                      el.indeterminate = someChecked;
                    }
                  }}
                  onChange={toggleAll}
                  disabled={visibleIds.length === 0}
                  aria-label="화면의 게시글 모두 선택"
                />
              </th>
              {SORT_COLUMNS.map((col, i) => {
                const active = col.key === sort;
                const width = columnWidth(col);
                const nextCol = SORT_COLUMNS[i + 1];
                return (
                  <th
                    key={col.key}
                    data-col={col.key}
                    className={col.className}
                    style={width ? { width } : undefined}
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
            {withReplies(pinnedPosts, 'pinned')}
            {pageRows(result?.content ?? [])}
            {!loading && result?.content.length === 0 && (
              <tr>
                <td colSpan={colCount} className="empty">
                  {keyword ? '검색 결과가 없습니다.' : '아직 글이 없습니다. 첫 글을 작성해 보세요.'}
                </td>
              </tr>
            )}
            {loading && !result && (
              <tr>
                <td colSpan={colCount} className="empty">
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
          onChange={(e) => changePageSize(Number(e.target.value))}
          aria-label="페이지당 게시글 수"
        >
          {PAGE_SIZE_OPTIONS.map((n) => (
            <option key={n} value={n}>
              {n}개씩
            </option>
          ))}
        </select>
      </div>

      <form className="search-bar" onSubmit={handleSearch} role="search">
        <select value={typeInput} onChange={(e) => setTypeInput(e.target.value as SearchType)} aria-label="검색 대상">
          <option value="">제목+내용</option>
          <option value="title">제목</option>
          <option value="content">내용</option>
          <option value="writer">작성자</option>
        </select>
        <input
          type="search"
          value={keywordInput}
          onChange={(e) => setKeywordInput(e.target.value)}
          placeholder="검색어를 입력하세요"
          maxLength={100}
          aria-label="검색어"
        />
        <button type="submit" className="btn icon-only" title="검색">
          <img src={searchImg} alt="검색" className="icon icon-ink" />
        </button>
        {keyword && (
          <button type="button" className="btn" onClick={resetSearch}>
            초기화
          </button>
        )}
      </form>
    </section>
  );
}
