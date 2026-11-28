import type { CSSProperties } from 'react';
import { useAuth } from '../auth/AuthContext';
import { MAX_COMMENT_DEPTH } from '../types/board';
import type { BoardComment } from '../types/board';
import { formatDateTime } from '../utils/format';
import CommentForm from './CommentForm';

interface Props {
  comment: BoardComment;
  hasReplies: boolean;
  replying: boolean;
  editing: boolean;
  onReply: () => void;
  onEdit: () => void;
  onCancel: () => void;
  onSubmitReply: (content: string) => Promise<void>;
  onSubmitEdit: (content: string) => Promise<void>;
  onDelete: () => void;
}

/**
 * 댓글 한 건 (depth 만큼 들여 쓴다, CSS 변수 --depth)
 * 답글·수정 폼을 열지는 부모(CommentSection)가 정하며, 이 컴포넌트는 버튼 표시와 이벤트 전달만 맡는다.
 */
export default function CommentItem({
  comment,
  hasReplies,
  replying,
  editing,
  onReply,
  onEdit,
  onCancel,
  onSubmitReply,
  onSubmitEdit,
  onDelete,
}: Props) {
  const atMaxDepth = comment.depth >= MAX_COMMENT_DEPTH;
  // 수정·삭제는 작성자 본인 또는 어드민 화면의 관리자만 (최종 판단은 서버, 403 NOT_OWNER)
  const { adminMode, canModify } = useAuth();
  const editable = canModify(comment.createdBy);
  // 어드민 화면의 관리자는 하위 댓글이 있어도 하위 댓글과 함께 삭제할 수 있다.
  const deleteBlocked = hasReplies && !adminMode;

  return (
    <li className={comment.depth > 1 ? 'comment reply' : 'comment'} style={{ '--depth': comment.depth } as CSSProperties}>
      <div className="comment-head">
        <strong>{comment.writer}</strong>
        <time>{formatDateTime(comment.createdAt)}</time>
        {comment.updatedAt && <span className="edited">수정됨</span>}
      </div>

      {editing ? (
        <CommentForm
          initialContent={comment.content}
          submitLabel="수정"
          onSubmit={onSubmitEdit}
          onCancel={onCancel}
        />
      ) : (
        <p className="comment-body">{comment.content}</p>
      )}

      {!editing && (
        <div className="comment-actions">
          <button
            type="button"
            onClick={onReply}
            disabled={atMaxDepth}
            title={atMaxDepth ? `댓글은 ${MAX_COMMENT_DEPTH}단계까지만 작성할 수 있습니다.` : undefined}
          >
            답글
          </button>
          {editable && (
            <>
              <button type="button" onClick={onEdit}>
                수정
              </button>
              <button
                type="button"
                onClick={onDelete}
                disabled={deleteBlocked}
                title={deleteBlocked ? '하위 댓글이 있는 댓글은 삭제할 수 없습니다.' : undefined}
              >
                삭제
              </button>
            </>
          )}
        </div>
      )}

      {replying && (
        <CommentForm
          submitLabel="답글 등록"
          placeholder={`${comment.writer}님에게 답글`}
          onSubmit={onSubmitReply}
          onCancel={onCancel}
        />
      )}
    </li>
  );
}
