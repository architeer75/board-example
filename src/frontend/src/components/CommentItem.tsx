import { useState } from 'react';
import type { CSSProperties } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import { MAX_COMMENT_DEPTH } from '../types/board';
import type { BoardComment } from '../types/board';
import { useBoardPaths, writerLinkTitle } from '../utils/area';
import { formatDateTime } from '../utils/format';
import { userPhotoUrl } from '../utils/photo';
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

/** 사진을 받지 못했을 때 보여 줄 프로필 글자의 배경색 (작성자 ID 마다 같은 색) */
const AVATAR_COLORS = ['#7a9eb8', '#8fae8b', '#c49a6c', '#a58cc4', '#c48a8a', '#6fa9a4'];

function avatarColor(userId: string): string {
  let hash = 0;
  for (const ch of userId.toLowerCase()) {
    hash = (hash * 31 + ch.charCodeAt(0)) | 0;
  }
  return AVATAR_COLORS[Math.abs(hash) % AVATAR_COLORS.length];
}

/**
 * 댓글 작성자의 회원 사진 (정사각형으로 잘라 보여 준다)
 * 사진을 받지 못하면(로그아웃, 네트워크 오류 등) 이름 첫 글자로 대신한다.
 */
function CommentAvatar({ comment }: { comment: BoardComment }) {
  const src = userPhotoUrl(comment.createdBy, comment.writerPhotoVersion);
  const [failedSrc, setFailedSrc] = useState<string | null>(null);
  if (src === failedSrc) {
    return (
      <span className="comment-avatar" style={{ background: avatarColor(comment.createdBy) }} aria-hidden="true">
        {comment.writer.charAt(0)}
      </span>
    );
  }
  return <img className="comment-avatar" src={src} alt="" loading="lazy" onError={() => setFailedSrc(src)} />;
}

/**
 * 댓글 한 건. 메신저 대화처럼 프로필 사진·이름 아래 말풍선에 내용을 넣고, 옆에 작성 시각을 둔다.
 * - 내 댓글은 노란 말풍선으로 구분한다. (정렬은 답글 들여쓰기를 지키기 위해 모두 왼쪽)
 * - 답글은 depth 만큼 오른쪽으로 들여 쓴다. (CSS 변수 --depth)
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
  const { user, adminMode, canModify } = useAuth();
  const editable = canModify(comment.createdBy);
  // 사용자 ID 는 서버에서 대소문자를 구분하지 않는다.
  const mine = !!user && user.userId.toLowerCase() === comment.createdBy.toLowerCase();
  // 어드민 화면의 관리자는 하위 댓글이 있어도 하위 댓글과 함께 삭제할 수 있다.
  const deleteBlocked = hasReplies && !adminMode;
  // 프로필 사진·이름을 누르면 작성자 회원 정보로 간다. (어드민 화면이면 사용자 관리 상세)
  const paths = useBoardPaths();
  const writerPath = paths.user(comment.createdBy);
  const writerTitle = writerLinkTitle(paths.admin);

  return (
    <li className={comment.depth > 1 ? 'comment reply' : 'comment'} style={{ '--depth': comment.depth } as CSSProperties}>
      {/* 이름 링크와 같은 곳으로 가므로 사진 링크는 Tab 이동·스크린 리더에서 뺀다. */}
      <Link to={writerPath} className="comment-avatar-link" title={writerTitle} tabIndex={-1} aria-hidden="true">
        <CommentAvatar comment={comment} />
      </Link>

      <div className="comment-main">
        <strong className="comment-writer">
          <Link to={writerPath} className="writer-link" title={writerTitle}>
            {comment.writer}
          </Link>
        </strong>

        {editing ? (
          <CommentForm
            initialContent={comment.content}
            submitLabel="수정"
            onSubmit={onSubmitEdit}
            onCancel={onCancel}
          />
        ) : (
          <div className="comment-line">
            <p className={mine ? 'comment-bubble mine' : 'comment-bubble'}>{comment.content}</p>
            <span className="comment-meta">
              {comment.updatedAt && <span className="edited">수정됨</span>}
              <time dateTime={comment.createdAt}>{formatDateTime(comment.createdAt)}</time>
            </span>
          </div>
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
      </div>
    </li>
  );
}
