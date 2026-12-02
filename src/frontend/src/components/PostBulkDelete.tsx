import { useCallback, useState } from 'react';
import { deletePosts } from '../api/boardApi';
import { toErrorMessage } from '../api/client';
import Modal from './Modal';

/**
 * [관리자] 체크한 게시글 여러 건 삭제
 *  - 선택한 글이 없으면 선택하라는 안내, 있으면 "N건의 게시글을 삭제하시겠습니까?" 확인(예/아니오) 후 삭제한다.
 *  - 서버는 논리 삭제(DELETED_YN = 'Y')하며, 그사이 다른 사람이 지운 글은 건너뛰고 실제 삭제 건수를 돌려준다.
 * 권한은 서버가 최종 판단한다. (관리자가 아니면 403 ADMIN_ONLY)
 */

type Phase =
  | { kind: 'idle' }
  | { kind: 'alert'; title: string; message: string }
  | { kind: 'confirm'; postIds: number[] }
  | { kind: 'deleting'; count: number }
  | { kind: 'done'; message: string };

interface Props {
  /** 체크한 게시글 ID */
  selectedIds: number[];
  /** 삭제 후 선택을 비우고 목록을 다시 불러온다. */
  onDeleted: () => void;
}

export default function PostBulkDelete({ selectedIds, onDeleted }: Props) {
  const [phase, setPhase] = useState<Phase>({ kind: 'idle' });
  const close = useCallback(() => setPhase({ kind: 'idle' }), []);

  const askDelete = () => {
    if (selectedIds.length === 0) {
      setPhase({ kind: 'alert', title: '게시글 삭제', message: '삭제할 게시글을 선택해 주세요.' });
      return;
    }
    setPhase({ kind: 'confirm', postIds: [...selectedIds] });
  };

  const runDelete = async (postIds: number[]) => {
    setPhase({ kind: 'deleting', count: postIds.length });
    try {
      const { requested, deleted } = await deletePosts(postIds);
      const skipped = requested - deleted;
      setPhase({
        kind: 'done',
        message:
          skipped > 0
            ? `${deleted.toLocaleString()}건의 게시글을 삭제했습니다. (${skipped.toLocaleString()}건은 이미 삭제된 글입니다)`
            : `${deleted.toLocaleString()}건의 게시글을 삭제했습니다.`,
      });
      onDeleted();
    } catch (e) {
      setPhase({ kind: 'alert', title: '게시글 삭제 실패', message: toErrorMessage(e) });
    }
  };

  return (
    <>
      <button type="button" className="btn danger" onClick={askDelete} disabled={phase.kind === 'deleting'}>
        삭제
      </button>

      {phase.kind === 'alert' && (
        <Modal title={phase.title} alert onClose={close}>
          <p className="form-error">{phase.message}</p>
          <div className="modal-actions">
            <button type="button" className="btn primary" onClick={close} autoFocus>
              확인
            </button>
          </div>
        </Modal>
      )}

      {phase.kind === 'confirm' && (
        <Modal title="게시글 삭제" onClose={close}>
          <p>{phase.postIds.length.toLocaleString()}건의 게시글을 삭제하시겠습니까?</p>
          <div className="modal-actions">
            <button type="button" className="btn" onClick={close}>
              아니오
            </button>
            <button type="button" className="btn primary danger-fill" onClick={() => void runDelete(phase.postIds)} autoFocus>
              예
            </button>
          </div>
        </Modal>
      )}

      {phase.kind === 'deleting' && (
        <Modal title="게시글 삭제">
          <p aria-live="polite">{phase.count.toLocaleString()}건의 게시글을 삭제하는 중입니다…</p>
        </Modal>
      )}

      {phase.kind === 'done' && (
        <Modal title="게시글 삭제 완료" onClose={close}>
          <p>{phase.message}</p>
          <div className="modal-actions">
            <button type="button" className="btn primary" onClick={close} autoFocus>
              확인
            </button>
          </div>
        </Modal>
      )}
    </>
  );
}
