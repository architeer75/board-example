/**
 * API 요청 진행 상태 (화면 가운데 로딩 표시 GlobalLoading 용)
 *
 * - api/client.ts 의 axios 인터셉터가 요청을 보낼 때 beginLoading(), 응답·오류를 받을 때 endLoading() 을 부른다.
 * - 여러 요청이 겹치면 모두 끝날 때까지 진행 중으로 본다. (진행 중 요청 수)
 * - React 밖(axios)에서 바뀌는 값이므로 useSyncExternalStore 로 구독한다.
 */
type Listener = () => void;

let pendingCount = 0;
const listeners = new Set<Listener>();

const emit = () => listeners.forEach((listener) => listener());

export function beginLoading(): void {
  pendingCount += 1;
  emit();
}

export function endLoading(): void {
  pendingCount = Math.max(0, pendingCount - 1);
  emit();
}

export function subscribeLoading(listener: Listener): () => void {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

/** 진행 중인 API 요청 수 */
export function getPendingCount(): number {
  return pendingCount;
}
