import type { ReactNode } from 'react';

interface Props {
  /** 전체 건수. 아직 불러오지 않았으면 undefined ('-' 로 표시) */
  total: number | undefined;
  /** 오른쪽에 둘 버튼들 (글쓰기, 엑셀 다운로드 등) */
  children?: ReactNode;
}

/**
 * 목록 표 바로 위 한 줄 : 왼쪽 어깨에 '총 N건', 오른쪽 어깨에 버튼들.
 * 게시글 목록·어드민 게시글 관리·사용자 관리가 같은 모양을 쓴다.
 */
export default function ListToolbar({ total, children }: Props) {
  return (
    <div className="list-toolbar">
      <p className="list-total" aria-live="polite">
        총 <strong className="count">{total === undefined ? '-' : total.toLocaleString()}</strong>건
      </p>
      {children && <div className="list-actions">{children}</div>}
    </div>
  );
}
