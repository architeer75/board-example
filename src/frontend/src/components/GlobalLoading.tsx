import { useEffect, useRef, useState, useSyncExternalStore } from 'react';
import { getPendingCount, subscribeLoading } from '../api/loading';
import loadingImg from '../assets/images/loading.webp';

/** 이 시간 안에 끝나는 요청에는 표시하지 않는다. (빠른 응답마다 화면이 깜빡이지 않도록) */
const SHOW_DELAY_MS = 300;

/** 한 번 보이면 이 시간은 유지한다. (보이자마자 사라지는 깜빡임 방지) */
const MIN_VISIBLE_MS = 400;

/**
 * API 요청 중 화면 가운데 로딩 표시 (Windows 부팅 화면 스타일의 원형 점 애니메이션)
 *
 * - axios 클라이언트(api/client.ts)로 보내는 모든 요청에 자동으로 뜬다. 띄우지 않을 요청은 설정에 showLoading: false 를 준다.
 *   (예: 자체 진행률 창이 있는 엑셀 업로드)
 * - 표시 중에는 화면 전체를 반투명하게 덮어 같은 버튼을 다시 누르는 일(중복 요청)을 막는다.
 * - 이미지는 투명 배경의 움직이는 WebP 로, src/frontend/tools/make_loading_image.py 로 만든다. (크기·색을 바꾸면 다시 만든다)
 *   배경이 투명이라 라이트·다크 모드의 로딩 카드 색(--surface)에 그대로 어울린다.
 */
export default function GlobalLoading() {
  const active = useSyncExternalStore(subscribeLoading, getPendingCount) > 0;
  const [visible, setVisible] = useState(false);
  const shownAt = useRef(0);

  useEffect(() => {
    if (active) {
      if (visible) {
        return undefined;
      }
      const timer = window.setTimeout(() => {
        shownAt.current = Date.now();
        setVisible(true);
      }, SHOW_DELAY_MS);
      return () => window.clearTimeout(timer);
    }
    if (!visible) {
      return undefined;
    }
    const remain = MIN_VISIBLE_MS - (Date.now() - shownAt.current);
    const timer = window.setTimeout(() => setVisible(false), Math.max(0, remain));
    return () => window.clearTimeout(timer);
  }, [active, visible]);

  if (!visible) {
    return null;
  }
  return (
    <div className="global-loading" role="status" aria-live="polite">
      <div className="global-loading-box">
        <img src={loadingImg} alt="" width={96} height={96} />
        <span className="sr-only">처리 중입니다. 잠시만 기다려 주세요.</span>
      </div>
    </div>
  );
}
