import { useEffect, useState } from 'react';
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom';
import { deletePost, fetchPost, fileDownloadUrl } from '../api/boardApi';
import { toErrorCode, toErrorMessage } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import CommentSection from '../components/CommentSection';
import type { Post } from '../types/board';
import attachImg from '../assets/images/attach.svg';
import lockImg from '../assets/images/lock.svg';
import replyImg from '../assets/images/reply.svg';
import { useBoardPaths, writerLinkTitle } from '../utils/area';
import { formatDateTime, formatFileSize } from '../utils/format';

/**
 * 게시글 상세 화면 (본문·첨부 파일·댓글)
 * - 목록으로 돌아갈 때 목록 화면이 넘겨 준 검색 조건(state.listSearch)을 되살린다.
 * - 수정 화면에는 읽은 게시글을 state 로 넘겨 다시 조회(조회수 증가)하지 않게 한다.
 * - 일반 게시판(/posts/:postId)과 어드민 게시글 관리(/admin/posts/:postId)가 함께 쓴다. (useBoardPaths)
 * - 답글도 붙박이글도 아닌 글에는 '답변하기' 버튼을 두어 답글 쓰기 화면(.../posts/:postId/reply)으로 보낸다.
 *   답글에는 답글을 달 수 없으므로 버튼이 없고(서버도 400 REPLY_TO_REPLY_NOT_ALLOWED), 대신 제목 위에 원글 링크를 보여 준다.
 */
export default function PostDetailPage() {
  const { postId } = useParams();
  const id = Number(postId);
  const navigate = useNavigate();
  const location = useLocation();
  const { adminMode, canModify } = useAuth();
  const paths = useBoardPaths();
  const listSearch = (location.state as { listSearch?: string } | null)?.listSearch ?? '';

  const [post, setPost] = useState<Post | null>(null);
  const [commentCnt, setCommentCnt] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!Number.isInteger(id)) {
      setError('잘못된 게시글 주소입니다.');
      setLoading(false);
      return;
    }
    let cancelled = false;
    setLoading(true);
    fetchPost(id)
      .then((data) => {
        if (!cancelled) {
          setPost(data);
          setCommentCnt(data.commentCnt);
          setError('');
        }
      })
      .catch((e) => {
        if (cancelled) {
          return;
        }
        // 볼 수 없는 비밀글이면 비밀번호 입력 화면으로 보낸다. (뒤로 가기로 이 주소에 다시 오지 않게 replace)
        if (toErrorCode(e) === 'SECRET_POST_LOCKED') {
          navigate(paths.secretPost(id), { replace: true, state: { listSearch } });
          return;
        }
        setPost(null);
        setError(toErrorMessage(e));
      })
      .finally(() => {
        if (!cancelled) {
          setLoading(false);
        }
      });
    return () => {
      cancelled = true;
    };
    // navigate·paths·listSearch 는 주소가 같으면 바뀌지 않으므로 게시글 ID 가 바뀔 때만 다시 조회한다.
  }, [id]);

  const goList = () => navigate({ pathname: paths.list, search: listSearch });

  const replyCnt = post?.replyCnt ?? 0;
  // 일반 사용자는 댓글이나 답글이 달린 글을 지울 수 없다. (서버 409 POST_HAS_COMMENTS / POST_HAS_REPLY_POSTS)
  const deleteBlockedReason =
    adminMode ? undefined
    : commentCnt > 0 ? '댓글이 달린 게시글은 삭제할 수 없습니다.'
    : replyCnt > 0 ? '답글이 달린 게시글은 삭제할 수 없습니다.'
    : undefined;

  const handleDelete = async () => {
    const attached = [commentCnt > 0 && `댓글 ${commentCnt}개`, replyCnt > 0 && `답글 ${replyCnt}개`].filter(Boolean);
    const message =
      attached.length > 0
        ? `${attached.join('와 ')}가 달린 게시글입니다. 삭제하면 함께 보이지 않습니다. 이 게시글을 삭제할까요?`
        : '이 게시글을 삭제할까요?';
    if (!window.confirm(message)) {
      return;
    }
    try {
      await deletePost(id);
      navigate(paths.list);
    } catch (e) {
      setError(toErrorMessage(e));
    }
  };

  if (loading) {
    return <p className="muted">불러오는 중입니다.</p>;
  }
  if (!post) {
    return (
      <div>
        <p className="form-error" role="alert">
          {error || '게시글을 찾을 수 없습니다.'}
        </p>
        <Link to={paths.list} className="btn">
          목록으로
        </Link>
      </div>
    );
  }

  return (
    <article>
      <header className="post-head">
        {post.parentPostId !== null && (
          <p className="reply-parent">
            <img src={replyImg} alt="" width={14} height={14} className="reply-icon" />
            {post.parentTitle ? (
              <>
                <Link to={paths.post(post.parentPostId)}>{post.parentTitle}</Link> 의 답글
              </>
            ) : (
              '삭제된 게시글의 답글'
            )}
          </p>
        )}
        <h1>
          {post.secret && (
            <img src={lockImg} alt="비밀글" title="비밀글" width={22} height={22} className="secret-icon" />
          )}
          {post.title}
        </h1>
        <p className="post-meta">
          <strong>
            <Link to={paths.user(post.createdBy)} className="writer-link" title={writerLinkTitle(paths.admin)}>
              {post.writer}
            </Link>
          </strong>
          <time>{formatDateTime(post.createdAt)}</time>
          {post.updatedAt && <span className="edited">수정됨</span>}
          <span>조회 {post.viewCnt.toLocaleString()}</span>
        </p>
      </header>

      <div className="post-body">{post.content}</div>

      {post.files && post.files.length > 0 && (
        <section className="attach-field" aria-label="첨부 파일">
          <span className="attach-label">첨부 파일 {post.files.length}개</span>
          <ul className="attach-list">
            {post.files.map((f) => (
              <li key={f.fileId}>
                <img src={attachImg} alt="" className="icon icon-muted" />
                <a className="attach-name" href={fileDownloadUrl(post.postId, f.fileId)} download={f.originFileName}>
                  {f.originFileName}
                </a>
                <span className="attach-size">{formatFileSize(f.fileSize)}</span>
              </li>
            ))}
          </ul>
        </section>
      )}

      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}

      <div className="post-actions">
        <button type="button" className="btn" onClick={goList}>
          목록
        </button>
        <span className="spacer" />
        {/* 답글과 붙박이글(공지)에는 답글을 달 수 없다. (서버 400 REPLY_TO_REPLY_NOT_ALLOWED / REPLY_TO_PINNED_NOT_ALLOWED) */}
        {post.parentPostId === null && !post.pinned && (
          <Link
            to={paths.replyPost(post.postId)}
            state={{ parent: { postId: post.postId, title: post.title }, listSearch }}
            className="btn primary"
          >
            답변하기
          </Link>
        )}
        {/* 수정·삭제는 작성자 본인 또는 어드민 화면의 관리자만 (최종 판단은 서버, 403 NOT_OWNER) */}
        {canModify(post.createdBy) && (
          <>
            <Link to={paths.editPost(post.postId)} state={{ post, listSearch }} className="btn">
              수정
            </Link>
            <button
              type="button"
              className="btn danger"
              onClick={() => void handleDelete()}
              disabled={deleteBlockedReason !== undefined}
              title={deleteBlockedReason}
            >
              삭제
            </button>
          </>
        )}
      </div>

      <CommentSection postId={post.postId} onCountChange={setCommentCnt} />
    </article>
  );
}
