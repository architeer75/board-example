import prevImg from '../assets/images/chevron-left.svg';
import nextImg from '../assets/images/chevron-right.svg';
import firstImg from '../assets/images/chevrons-left.svg';
import lastImg from '../assets/images/chevrons-right.svg';

/** 한 번에 보여 주는 페이지 번호 개수 (이전/다음 버튼은 묶음 단위로 이동) */
const PAGE_BLOCK = 10;

interface Props {
  page: number;
  totalPages: number;
  onChange: (page: number) => void;
}

/**
 * 페이지 번호 목록 : << 맨 앞 / < 이전 묶음 / 번호 / > 다음 묶음 / >> 맨 끝
 * 전체가 1페이지 이하이면 그리지 않는다.
 */
export default function Pagination({ page, totalPages, onChange }: Props) {
  if (totalPages <= 1) {
    return null;
  }
  const start = Math.floor((page - 1) / PAGE_BLOCK) * PAGE_BLOCK + 1;
  const end = Math.min(start + PAGE_BLOCK - 1, totalPages);
  const pages = Array.from({ length: end - start + 1 }, (_, i) => start + i);

  return (
    <nav className="pagination" aria-label="페이지 이동">
      <button
        type="button"
        className="page-nav"
        disabled={page === 1}
        onClick={() => onChange(1)}
        aria-label="첫 페이지"
      >
        <img src={firstImg} alt="" className="icon icon-ink" />
      </button>
      <button
        type="button"
        className="page-nav"
        disabled={start === 1}
        onClick={() => onChange(start - 1)}
        aria-label="이전 페이지 묶음"
      >
        <img src={prevImg} alt="" className="icon icon-ink" />
      </button>
      {pages.map((p) => (
        <button
          key={p}
          type="button"
          className={p === page ? 'page-num current' : 'page-num'}
          aria-current={p === page ? 'page' : undefined}
          onClick={() => onChange(p)}
        >
          {p}
        </button>
      ))}
      <button
        type="button"
        className="page-nav"
        disabled={end === totalPages}
        onClick={() => onChange(end + 1)}
        aria-label="다음 페이지 묶음"
      >
        <img src={nextImg} alt="" className="icon icon-ink" />
      </button>
      <button
        type="button"
        className="page-nav"
        disabled={page === totalPages}
        onClick={() => onChange(totalPages)}
        aria-label="마지막 페이지"
      >
        <img src={lastImg} alt="" className="icon icon-ink" />
      </button>
    </nav>
  );
}
