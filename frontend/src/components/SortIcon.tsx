import type { SortOrder } from '../types/board';

/** 정렬 중인 목록 헤더 옆의 방향 표시 (▲ 오름차순 / ▼ 내림차순). 게시글 목록·사용자 관리가 같이 쓴다. */
export default function SortIcon({ order }: { order: SortOrder }) {
  return (
    <svg className="sort-icon" viewBox="0 0 10 10" width="10" height="10" aria-hidden="true">
      {order === 'asc' ? <path d="M5 2 9 8H1z" /> : <path d="M5 8 1 2h8z" />}
    </svg>
  );
}
