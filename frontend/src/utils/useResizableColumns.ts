import { useEffect, useRef, useState } from 'react';
import { loadColumnWidths, saveColumnWidths } from './columnWidths';
import type { ColumnWidths } from './columnWidths';

export interface ResizableColumn<K extends string> {
  key: K;
  /** 기본 너비(px). 남는 폭을 맡는 열(flexKey)은 정하지 않는다. */
  width?: number;
}

interface Options<K extends string> {
  /** 너비를 기억할 localStorage 키 (utils/columnWidths.ts 의 *_COLUMN_WIDTHS_KEY) */
  storageKey: string;
  columns: readonly ResizableColumn<K>[];
  /** 너비를 정하지 않고 남는 폭을 모두 쓰는 열 */
  flexKey: K;
  /** 다른 열의 최소 너비(px) */
  minWidth: number;
  /** 남는 폭을 맡는 열의 최소 너비(px) */
  minFlexWidth: number;
}

const clamp = (value: number, min: number, max: number): number => Math.round(Math.min(Math.max(value, min), max));

/**
 * 표 헤더 경계선을 끌어 열 너비를 바꾸는 상태 (components/ColumnResizer 와 함께 쓴다)
 *  - 경계선 왼쪽·오른쪽 열 너비를 함께 바꿔 표 전체 폭은 그대로 둔다.
 *    한쪽이 남는 폭을 맡는 열(flexKey)이면 다른 쪽만 바꾸고, 그 열이 minFlexWidth 아래로 줄지 않게 한다.
 *  - 바꾼 너비는 storageKey 로 브라우저에 기억한다. 더블클릭하면 양쪽 열을 기본 너비로 되돌린다.
 *  - 헤더 th 에 data-col={열 key} 를 붙여야 끌기 시작할 때의 실제 너비를 잴 수 있다.
 */
export function useResizableColumns<K extends string>({
  storageKey,
  columns,
  flexKey,
  minWidth,
  minFlexWidth,
}: Options<K>) {
  const [widths, setWidths] = useState<ColumnWidths>(() => loadColumnWidths(storageKey));
  const tableRef = useRef<HTMLTableElement>(null);
  /** 끌기를 시작할 때의 실제 열 너비 (끄는 동안 움직인 거리를 이 값에 더한다) */
  const resizeBase = useRef<Record<string, number>>({});

  useEffect(() => saveColumnWidths(widths, storageKey), [widths, storageKey]);

  /** 열 너비(px). 남는 폭을 맡는 열은 undefined */
  const columnWidth = (col: ResizableColumn<K>): number | undefined =>
    col.key === flexKey ? undefined : (widths[col.key] ?? col.width);

  /** 좁은 화면에서도 남는 폭을 맡는 열이 minFlexWidth 를 지키도록 표의 최소 폭을 잡는다. (넘치면 표만 가로 스크롤) */
  const tableMinWidth = columns.reduce((sum, col) => sum + (columnWidth(col) ?? minFlexWidth), 0);

  const startResize = () => {
    const base: Record<string, number> = {};
    tableRef.current?.querySelectorAll<HTMLElement>('th[data-col]').forEach((th) => {
      base[th.dataset.col as string] = th.getBoundingClientRect().width;
    });
    resizeBase.current = base;
  };

  const resizeColumns = (left: K, right: K, delta: number) => {
    const base = resizeBase.current;
    const flexRoom = Math.max(0, base[flexKey] - minFlexWidth);
    let next: ColumnWidths;
    if (right === flexKey) {
      next = { [left]: clamp(base[left] + delta, minWidth, base[left] + flexRoom) };
    } else if (left === flexKey) {
      next = { [right]: clamp(base[right] - delta, minWidth, base[right] + flexRoom) };
    } else {
      const pair = base[left] + base[right];
      const leftWidth = clamp(base[left] + delta, minWidth, pair - minWidth);
      next = { [left]: leftWidth, [right]: Math.round(pair - leftWidth) };
    }
    setWidths((prev) => ({ ...prev, ...next }));
  };

  const resetColumns = (left: K, right: K) =>
    setWidths((prev) => {
      const next = { ...prev };
      delete next[left];
      delete next[right];
      return next;
    });

  return { tableRef, columnWidth, tableMinWidth, startResize, resizeColumns, resetColumns };
}
