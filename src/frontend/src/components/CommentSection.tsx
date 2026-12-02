import { useCallback, useEffect, useMemo, useState } from 'react';
import { createComment, deleteComment, fetchComments, updateComment } from '../api/boardApi';
import { toErrorMessage } from '../api/client';
import type { BoardComment } from '../types/board';
import CommentForm from './CommentForm';
import CommentItem from './CommentItem';

interface Props {
  postId: number;
  onCountChange: (count: number) => void;
}

/**
 * 게시글 상세의 댓글 영역 (목록·등록·답글·수정·삭제)
 * - 댓글을 바꾸면 목록을 다시 불러오고, 건수를 onCountChange 로 상세 화면에 알린다. (게시글 삭제 가능 여부 판단)
 * - 답글 폼과 수정 폼은 한 번에 하나만 연다.
 */
export default function CommentSection({ postId, onCountChange }: Props) {
  const [comments, setComments] = useState<BoardComment[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [replyTo, setReplyTo] = useState<number | null>(null);
  const [editing, setEditing] = useState<number | null>(null);

  const reload = useCallback(async () => {
    try {
      const list = await fetchComments(postId);
      setComments(list);
      onCountChange(list.length);
      setError('');
    } catch (e) {
      setError(toErrorMessage(e));
    } finally {
      setLoading(false);
    }
  }, [postId, onCountChange]);

  useEffect(() => {
    void reload();
  }, [reload]);

  // 부모 댓글 ID → 바로 아래 댓글 ID 목록. 하위 댓글 여부·개수를 댓글마다 전체 목록을 다시 훑지 않고 구한다.
  // 하위 댓글을 가진 댓글은 삭제 버튼을 미리 비활성화한다. (최종 판단은 서버)
  const childrenByParent = useMemo(() => {
    const map = new Map<number, number[]>();
    for (const c of comments) {
      if (c.parentId === null) {
        continue;
      }
      const siblings = map.get(c.parentId);
      if (siblings) {
        siblings.push(c.commentId);
      } else {
        map.set(c.parentId, [c.commentId]);
      }
    }
    return map;
  }, [comments]);

  const closeForms = () => {
    setReplyTo(null);
    setEditing(null);
  };

  const handleCreate = async (parentId: number | null, content: string) => {
    await createComment(postId, { content, parentId });
    closeForms();
    await reload();
  };

  const handleUpdate = async (commentId: number, content: string) => {
    await updateComment(postId, commentId, { content });
    closeForms();
    await reload();
  };

  /** 하위 댓글 수 (자식, 손자 ... 모두) */
  const countDescendants = (commentId: number): number =>
    (childrenByParent.get(commentId) ?? []).reduce((sum, childId) => sum + 1 + countDescendants(childId), 0);

  const handleDelete = async (commentId: number) => {
    const replies = countDescendants(commentId);
    const message =
      replies > 0 ? `하위 댓글 ${replies}개도 함께 삭제됩니다. 이 댓글을 삭제할까요?` : '이 댓글을 삭제할까요?';
    if (!window.confirm(message)) {
      return;
    }
    try {
      await deleteComment(postId, commentId);
      await reload();
    } catch (e) {
      setError(toErrorMessage(e));
    }
  };

  return (
    <section className="comments" aria-label="댓글">
      <h2>
        댓글 <span className="count">{comments.length}</span>
      </h2>

      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}
      {loading && <p className="muted">댓글을 불러오는 중입니다.</p>}
      {!loading && comments.length === 0 && !error && (
        <p className="muted">첫 댓글을 남겨 보세요.</p>
      )}

      <ul className="comment-list">
        {comments.map((c) => (
          <CommentItem
            key={c.commentId}
            comment={c}
            hasReplies={childrenByParent.has(c.commentId)}
            replying={replyTo === c.commentId}
            editing={editing === c.commentId}
            onReply={() => {
              closeForms();
              setReplyTo(c.commentId);
            }}
            onEdit={() => {
              closeForms();
              setEditing(c.commentId);
            }}
            onCancel={closeForms}
            onSubmitReply={(content) => handleCreate(c.commentId, content)}
            onSubmitEdit={(content) => handleUpdate(c.commentId, content)}
            onDelete={() => void handleDelete(c.commentId)}
          />
        ))}
      </ul>

      <CommentForm
        submitLabel="댓글 등록"
        onSubmit={(content) => handleCreate(null, content)}
      />
    </section>
  );
}
