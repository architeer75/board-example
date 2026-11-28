import { USER_STATUS_LABELS } from '../../types/board';

/** [어드민] 사용자 상태 표시 (정상 / 잠김 / 탈퇴를 색으로 구분) */
export default function UserStatusBadge({ status }: { status: string }) {
  return <span className={`status-badge status-${status.toLowerCase()}`}>{USER_STATUS_LABELS[status] ?? status}</span>;
}
