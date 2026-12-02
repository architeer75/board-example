/**
 * 목록 표 열 너비 기억하기 (게시글 목록, 어드민 게시글 관리, 어드민 사용자 관리)
 *
 * - 헤더 경계선을 끌어 바꾼 열 너비(px)를 브라우저 localStorage 에 저장해
 *   상세 화면에 다녀오거나 브라우저를 다시 켜도 같은 너비로 보여 준다.
 * - 저장값이 없거나 깨졌으면 CSS 기본 너비를 쓴다. 저장이 막힌 환경이면 화면을 떠날 때까지만 유지한다.
 * - 표마다 열 구성이 다르므로 따로 저장한다. (일반 게시판과 어드민 게시글 관리도 체크박스 열이 달라 따로 저장)
 */
const COLUMN_WIDTHS_KEY = 'board.postList.columnWidths';

/** 어드민 게시글 관리 목록의 열 너비 저장 키 */
export const ADMIN_COLUMN_WIDTHS_KEY = 'board.admin.postList.columnWidths';

/** 어드민 사용자 관리 목록의 열 너비 저장 키 */
export const ADMIN_USER_COLUMN_WIDTHS_KEY = 'board.admin.userList.columnWidths';

export type ColumnWidths = Partial<Record<string, number>>;

/** 저장한 열 너비. 없거나 읽을 수 없으면 빈 객체 */
export function loadColumnWidths(key: string = COLUMN_WIDTHS_KEY): ColumnWidths {
  try {
    const parsed: unknown = JSON.parse(localStorage.getItem(key) ?? '{}');
    if (!parsed || typeof parsed !== 'object') {
      return {};
    }
    return Object.fromEntries(
      Object.entries(parsed).filter(([, v]) => typeof v === 'number' && Number.isFinite(v) && v > 0),
    ) as ColumnWidths;
  } catch {
    return {};
  }
}

export function saveColumnWidths(widths: ColumnWidths, key: string = COLUMN_WIDTHS_KEY): void {
  try {
    if (Object.keys(widths).length === 0) {
      localStorage.removeItem(key);
    } else {
      localStorage.setItem(key, JSON.stringify(widths));
    }
  } catch {
    // 저장할 수 없는 환경이면 기억하지 않는다.
  }
}
