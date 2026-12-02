import { useEffect, useState } from 'react';
import type { ChangeEvent, FocusEvent, FormEvent } from 'react';
import { useLocation, useNavigate, useParams } from 'react-router-dom';
import { createPost, fetchPost, updatePost } from '../api/boardApi';
import { toErrorMessage } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { MAX_PINNED_POSTS, SECRET_PASSWORD_HINT, SECRET_PASSWORD_PATTERN } from '../types/board';
import type { Post, PostForm } from '../types/board';
import { useBoardPaths } from '../utils/area';
import { formatFileSize } from '../utils/format';
import lockImg from '../assets/images/lock.svg';
import replyImg from '../assets/images/reply.svg';

/** 어드민 글쓰기(공지)의 제목 머리말 */
const NOTICE_TITLE_PREFIX = '[공지] ';
/** 답글 쓰기의 제목 머리말 (원글 제목 앞에 붙여 채워 두며 사용자가 바꿀 수 있다) */
const REPLY_TITLE_PREFIX = '[Re] ';

/**
 * 게시글 등록·수정·답글 쓰기 화면
 *   (/posts/new, /posts/:postId/edit, /posts/:postId/reply, 어드민 /admin/posts/new, .../edit, .../reply)
 * - 수정은 상세 화면이 넘긴 게시글(state.post)을 쓰고, 주소로 바로 들어온 경우에만 조회한다.
 * - 첨부 파일은 등록할 때만(답글 포함) 추가할 수 있다.
 * - 답글 쓰기(.../posts/:postId/reply, postId = 원글 ID) : 제목을 '[Re] 원글 제목'으로 채워 두고 원글 ID 와 함께 등록한다.
 *   원글 제목은 상세 화면이 넘긴 state.parent 를 쓰고, 주소로 바로 들어온 경우에만 원글을 조회한다.
 * - 비밀글 : '비밀글로 등록' 을 고르면 바로 오른쪽에 비밀번호(숫자 네 자리) 칸이 나온다. 답글도 비밀글로 등록할 수 있다.
 *   비밀글 수정에서 비밀번호를 비워 두면 기존 비밀번호를 그대로 쓴다.
 * - 붙박이글 칸은 어드민 화면에서만 보여 준다. (붙박이글은 관리자만 등록하며 서버도 403 ADMIN_ONLY) 답글은 붙박이글이 될 수 없다.
 * - 어드민 게시글 관리의 글쓰기(/admin/posts/new)는 공지 등록 화면이다. 항상 붙박이글로 등록하고(체크 해제 불가)
 *   제목은 '[공지] '로 시작하게 채워 둔다. 어드민의 글 수정은 일반 글쓰기와 같다.
 */
export default function PostFormPage() {
  const { postId } = useParams();
  const navigate = useNavigate();
  const location = useLocation();
  /** 답글 쓰기 (주소의 postId 는 원글 ID) */
  const replyMode = location.pathname.endsWith('/reply');
  const isEdit = postId !== undefined && !replyMode;
  const parentPostId = replyMode ? Number(postId) : undefined;
  const passedState = location.state as {
    post?: Post;
    parent?: { postId: number; title: string };
    listSearch?: string;
  } | null;
  const passedPost = isEdit ? passedState?.post : undefined;
  const passedParent = replyMode ? passedState?.parent : undefined;
  const { canModify } = useAuth();
  const paths = useBoardPaths();
  /** 어드민 글쓰기 = 공지 등록 (붙박이글 고정, 제목 머리말) */
  const noticeMode = paths.admin && !isEdit && !replyMode;
  const [ownerId, setOwnerId] = useState<string | undefined>(passedPost?.createdBy);
  /** 원글 제목 (답글 쓰기 화면 위에 보여 준다) */
  const [parentTitle, setParentTitle] = useState(passedParent?.title ?? '');
  /** 수정 중인 글이 답글인지 (답글이면 붙박이글 칸을 보여 주지 않는다) */
  const [editingReply, setEditingReply] = useState(passedPost ? passedPost.parentPostId !== null : false);
  // 붙박이글 칸 : 어드민 화면에서만, 답글 쓰기·답글 수정이 아닐 때만
  const showPinned = paths.admin && !replyMode && !editingReply;

  const [form, setForm] = useState<PostForm>({
    title:
      passedPost?.title ??
      (noticeMode ? NOTICE_TITLE_PREFIX : passedParent ? `${REPLY_TITLE_PREFIX}${passedParent.title}` : ''),
    content: passedPost?.content ?? '',
    pinned: passedPost?.pinned ?? noticeMode,
    secret: passedPost?.secret ?? false,
  });
  /** 비밀글 비밀번호 입력값 (숫자 네 자리. 수정에서 비워 두면 기존 비밀번호 유지) */
  const [secretPassword, setSecretPassword] = useState('');
  /** 수정 전부터 비밀글이었는지 (그렇다면 비밀번호를 비워도 된다) */
  const [wasSecret, setWasSecret] = useState(passedPost?.secret ?? false);
  const [loadingParent, setLoadingParent] = useState(replyMode && !passedParent);
  // 첨부 파일은 새 글 등록 때만 추가할 수 있다. (수정 화면에서는 변경 불가)
  const [files, setFiles] = useState<File[]>([]);
  const [loading, setLoading] = useState(isEdit && !passedPost);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  // 상세 화면을 거치지 않고 수정 주소로 직접 들어온 경우에만 조회한다. (조회수가 늘어나는 점에 유의)
  useEffect(() => {
    if (!isEdit || passedPost) {
      return;
    }
    let cancelled = false;
    fetchPost(Number(postId))
      .then((post) => {
        if (!cancelled) {
          setForm({ title: post.title, content: post.content ?? '', pinned: post.pinned, secret: post.secret });
          setWasSecret(post.secret);
          setOwnerId(post.createdBy);
          setEditingReply(post.parentPostId !== null);
        }
      })
      .catch((e) => {
        if (!cancelled) {
          setError(toErrorMessage(e));
        }
      })
      .finally(() => {
        if (!cancelled) {
          setLoading(false);
        }
      });
    return () => {
      cancelled = true;
    };
  }, [isEdit, passedPost, postId]);

  // 상세 화면을 거치지 않고 답글 쓰기 주소로 직접 들어온 경우에만 원글을 조회한다. (원글 조회수가 늘어난다)
  useEffect(() => {
    if (!replyMode || passedParent) {
      return;
    }
    let cancelled = false;
    fetchPost(Number(postId))
      .then((parent) => {
        if (cancelled) {
          return;
        }
        if (parent.parentPostId !== null) {
          setError('답글에는 답글을 달 수 없습니다. 의견은 댓글로 남겨 주세요.');
          return;
        }
        if (parent.pinned) {
          setError('붙박이글에는 답글을 달 수 없습니다.');
          return;
        }
        setParentTitle(parent.title);
        setForm((prev) => ({ ...prev, title: `${REPLY_TITLE_PREFIX}${parent.title}` }));
      })
      .catch((e) => {
        if (!cancelled) {
          setError(toErrorMessage(e));
        }
      })
      .finally(() => {
        if (!cancelled) {
          setLoadingParent(false);
        }
      });
    return () => {
      cancelled = true;
    };
  }, [replyMode, passedParent, postId]);

  const change = (field: 'title' | 'content', value: string) => setForm((prev) => ({ ...prev, [field]: value }));

  const addFiles = (e: ChangeEvent<HTMLInputElement>) => {
    const picked = Array.from(e.target.files ?? []);
    setFiles((prev) => [...prev, ...picked]);
    e.target.value = ''; // 같은 파일을 지웠다가 다시 고를 수 있도록 초기화
  };

  // 공지 글쓰기는 머리말('[공지] ') 뒤에 바로 이어 쓰도록 커서를 끝에 둔다.
  const moveCaretToEnd = (e: FocusEvent<HTMLInputElement>) => {
    const end = e.target.value.length;
    e.target.setSelectionRange(end, end);
  };

  const removeFile = (index: number) => setFiles((prev) => prev.filter((_, i) => i !== index));

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    const body: PostForm = {
      title: form.title.trim(),
      content: form.content.trim(),
      // 붙박이글 칸이 없는 화면은 보내지 않는다. (등록은 일반 글, 수정은 기존 값 그대로)
      pinned: showPinned ? noticeMode || form.pinned : undefined,
      parentPostId,
      secret: form.secret,
      // 비어 있으면 보내지 않는다. (빈 문자열은 서버 형식 검사에 걸리고, 비밀글 수정에서는 기존 비밀번호를 쓴다)
      secretPassword: form.secret && secretPassword ? secretPassword : undefined,
    };
    if (form.secret) {
      const needPassword = !(isEdit && wasSecret);
      if ((needPassword || secretPassword) && !SECRET_PASSWORD_PATTERN.test(secretPassword)) {
        setError(SECRET_PASSWORD_HINT);
        return;
      }
    }
    // 공지·답글 머리말만 있고 제목을 쓰지 않은 경우도 제목이 없는 것으로 본다.
    if (
      !body.title ||
      body.title === NOTICE_TITLE_PREFIX.trim() ||
      body.title === REPLY_TITLE_PREFIX.trim() ||
      !body.content
    ) {
      setError('제목과 내용을 모두 입력해 주세요.');
      return;
    }
    setSaving(true);
    try {
      const saved = isEdit ? await updatePost(Number(postId), body) : await createPost(body, files);
      // 상세 화면에서 목록으로 돌아갈 때 쓸 검색 조건을 이어 넘긴다.
      navigate(paths.post(saved.postId), { replace: true, state: { listSearch: passedState?.listSearch } });
    } catch (err) {
      // 붙박이글이 이미 최대 개수이면 서버 메시지(PINNED_LIMIT_EXCEEDED)를 그대로 보여 준다.
      setError(toErrorMessage(err));
      setSaving(false);
    }
  };

  if (loading || loadingParent) {
    return <p className="muted">불러오는 중입니다.</p>;
  }
  if (isEdit && ownerId !== undefined && !canModify(ownerId)) {
    return (
      <p className="form-error" role="alert">
        본인이 작성한 글만 수정할 수 있습니다.
      </p>
    );
  }

  return (
    <form className="post-form" onSubmit={handleSubmit}>
      <h1>{isEdit ? '글 수정' : replyMode ? '답글 쓰기' : '글쓰기'}</h1>
      {replyMode && parentTitle && (
        <p className="reply-parent">
          <img src={replyImg} alt="" width={14} height={14} className="reply-icon" />
          <strong>{parentTitle}</strong> 에 답글을 씁니다.
        </p>
      )}

      <label>
        제목
        <input
          type="text"
          value={form.title}
          onChange={(e) => change('title', e.target.value)}
          maxLength={200}
          autoFocus={noticeMode}
          onFocus={noticeMode ? moveCaretToEnd : undefined}
        />
      </label>
      <label>
        내용
        <textarea value={form.content} onChange={(e) => change('content', e.target.value)} rows={14} maxLength={10000} />
      </label>

      {showPinned && (
        <div className="pin-field">
          <label className="pin-check">
            <input
              type="checkbox"
              checked={noticeMode || Boolean(form.pinned)}
              onChange={(e) => setForm((prev) => ({ ...prev, pinned: e.target.checked }))}
              disabled={noticeMode}
            />
            붙박이글로 등록
          </label>
          <span className="muted pin-hint">
            {noticeMode
              ? `어드민에서 쓰는 글은 공지로, 항상 붙박이글로 등록됩니다. (최대 ${MAX_PINNED_POSTS}개)`
              : `목록의 모든 페이지 맨 위에 고정됩니다. (최대 ${MAX_PINNED_POSTS}개)`}
          </span>
        </div>
      )}

      {isEdit ? (
        passedPost?.files &&
        passedPost.files.length > 0 && (
          <div className="attach-field">
            <span className="attach-label">첨부 파일</span>
            <ul className="attach-list">
              {passedPost.files.map((f) => (
                <li key={f.fileId}>
                  <span className="attach-name">{f.originFileName}</span>
                  <span className="attach-size">{formatFileSize(f.fileSize)}</span>
                </li>
              ))}
            </ul>
            <p className="muted attach-hint">첨부 파일은 수정할 수 없습니다.</p>
          </div>
        )
      ) : (
        <div className="attach-field">
          <label className="attach-label" htmlFor="attach-input">
            첨부 파일
          </label>
          <input id="attach-input" type="file" multiple onChange={addFiles} />
          {files.length > 0 && (
            <ul className="attach-list">
              {files.map((f, i) => (
                <li key={`${f.name}-${f.lastModified}-${i}`}>
                  <span className="attach-name">{f.name}</span>
                  <span className="attach-size">{formatFileSize(f.size)}</span>
                  <button type="button" className="btn small" onClick={() => removeFile(i)} aria-label={`${f.name} 첨부 취소`}>
                    삭제
                  </button>
                </li>
              ))}
            </ul>
          )}
        </div>
      )}

      <div className="secret-field">
        <label className="pin-check">
          <input
            type="checkbox"
            checked={Boolean(form.secret)}
            onChange={(e) => setForm((prev) => ({ ...prev, secret: e.target.checked }))}
          />
          <img src={lockImg} alt="" width={16} height={16} className="secret-icon" />
          비밀글로 등록
        </label>
        {form.secret && (
          <input
            type="password"
            className="secret-password"
            inputMode="numeric"
            autoComplete="new-password"
            maxLength={4}
            value={secretPassword}
            // 숫자 말고는 입력되지 않게 걸러 낸다. (네 자리까지)
            onChange={(e) => setSecretPassword(e.target.value.replace(/\D/g, '').slice(0, 4))}
            placeholder={isEdit && wasSecret ? '바꿀 때만 입력' : '숫자 네 자리'}
            aria-label="비밀글 비밀번호"
          />
        )}
        <span className="muted pin-hint">
          {form.secret
            ? SECRET_PASSWORD_HINT
            : '작성자와 관리자만 내용을 볼 수 있고, 다른 사람은 비밀번호를 알아야 볼 수 있습니다.'}
        </span>
      </div>

      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}

      <div className="post-actions">
        <button type="button" className="btn" onClick={() => navigate(-1)}>
          취소
        </button>
        <span className="spacer" />
        <button type="submit" className="btn primary" disabled={saving}>
          {isEdit ? '수정 완료' : '등록'}
        </button>
      </div>
    </form>
  );
}
