import { useEffect, useRef } from 'react';
import type { KeyboardEvent, PointerEvent } from 'react';

/** 키보드(←/→)로 한 번에 늘이거나 줄이는 너비(px) */
const KEY_STEP = 16;

interface Props {
  /** 스크린 리더에 읽힐 경계선 이름 (예: "작성자 열 너비") */
  label: string;
  /** 끌기 시작 : 부모가 이 시점의 열 너비를 기준값으로 잡아 둔다. */
  onStart: () => void;
  /** 끌기 중 : 시작 위치에서 움직인 거리(px, 오른쪽이 +)를 넘긴다. */
  onResize: (delta: number) => void;
  /** 더블클릭 : 양쪽 열을 기본 너비로 되돌린다. */
  onReset: () => void;
}

/**
 * 표 헤더 오른쪽 경계선에 두는 열 너비 조절 손잡이
 *  - 마우스를 올리면 col-resize 커서와 강조 선이 보이고, 좌우로 끌어 너비를 바꾼다. (포인터 이벤트라 터치도 된다)
 *  - 더블클릭하면 기본 너비로 되돌리고, 포커스를 두고 ←/→ 키로도 조절할 수 있다.
 */
export default function ColumnResizer({ label, onStart, onResize, onReset }: Props) {
  const startX = useRef<number | null>(null);

  // 끄는 도중 화면을 떠나도 커서·선택 막기가 남지 않게 한다.
  useEffect(() => () => document.body.classList.remove('col-resizing'), []);

  const end = (e: PointerEvent<HTMLDivElement>) => {
    if (startX.current === null) {
      return;
    }
    startX.current = null;
    e.currentTarget.releasePointerCapture(e.pointerId);
    document.body.classList.remove('col-resizing');
  };

  const handlePointerDown = (e: PointerEvent<HTMLDivElement>) => {
    if (e.button !== 0) {
      return;
    }
    e.preventDefault();
    e.currentTarget.setPointerCapture(e.pointerId);
    startX.current = e.clientX;
    // 끄는 동안 포인터가 손잡이를 벗어나도 커서를 유지하고 글자가 선택되지 않게 한다.
    document.body.classList.add('col-resizing');
    onStart();
  };

  const handlePointerMove = (e: PointerEvent<HTMLDivElement>) => {
    if (startX.current !== null) {
      onResize(e.clientX - startX.current);
    }
  };

  const handleKeyDown = (e: KeyboardEvent<HTMLDivElement>) => {
    if (e.key !== 'ArrowLeft' && e.key !== 'ArrowRight') {
      return;
    }
    e.preventDefault();
    onStart();
    onResize(e.key === 'ArrowRight' ? KEY_STEP : -KEY_STEP);
  };

  return (
    <div
      className="col-resizer"
      role="separator"
      aria-orientation="vertical"
      aria-label={label}
      title="끌어서 너비 조절 (더블클릭하면 기본 너비)"
      tabIndex={0}
      onPointerDown={handlePointerDown}
      onPointerMove={handlePointerMove}
      onPointerUp={end}
      onPointerCancel={end}
      onDoubleClick={onReset}
      onKeyDown={handleKeyDown}
    />
  );
}
