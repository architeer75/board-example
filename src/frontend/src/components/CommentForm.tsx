import { useState } from 'react';
import type { FormEvent } from 'react';
import { toErrorMessage } from '../api/client';

/** 댓글 최대 길이 (서버 BoardCommentVo.content @Size, TB_BOARD_COMMENT.CONTENT varchar(1000)) */
const MAX_LENGTH = 1000;

interface Props {
  initialContent?: string;
  submitLabel: string;
  placeholder?: string;
  onSubmit: (content: string) => Promise<void>;
  onCancel?: () => void;
}

/**
 * 댓글 입력 폼 (새 댓글·답글·수정 공용)
 * - onCancel 이 있으면 답글·수정 폼이다. 취소 버튼을 보이고, 저장한 뒤 입력값을 비우지 않는다. (부모가 폼을 닫는다)
 * - 저장 오류는 폼 아래에 보여 주고 입력값은 그대로 둔다.
 */
export default function CommentForm({
  initialContent = '',
  submitLabel,
  placeholder = '댓글을 입력하세요',
  onSubmit,
  onCancel,
}: Props) {
  const [content, setContent] = useState(initialContent);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (!content.trim()) {
      setError('내용을 입력해 주세요.');
      return;
    }
    setSaving(true);
    try {
      await onSubmit(content.trim());
      if (!onCancel) {
        setContent('');
      }
      setError('');
    } catch (err) {
      setError(toErrorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  return (
    <form className="comment-form" onSubmit={handleSubmit}>
      <textarea
        value={content}
        onChange={(e) => setContent(e.target.value)}
        placeholder={placeholder}
        maxLength={MAX_LENGTH}
        rows={3}
        aria-label="댓글 내용"
      />
      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}
      <div className="comment-form-actions">
        <span className="counter">
          {content.length}/{MAX_LENGTH}
        </span>
        {onCancel && (
          <button type="button" className="btn" onClick={onCancel}>
            취소
          </button>
        )}
        <button type="submit" className="btn primary" disabled={saving}>
          {submitLabel}
        </button>
      </div>
    </form>
  );
}
