import clipImg from '../assets/images/clip.svg';
import type { Post } from '../types/board';

interface Props {
  post: Pick<Post, 'commentCnt' | 'hasFile'>;
}

/**
 * 게시글 목록 제목 뒤에 붙는 표시 (일반 게시판·어드민 목록, 붙박이글 포함)
 * - 댓글이 있으면 [댓글 수], 첨부 파일이 있으면 한 칸 띄우고 45도 기울인 클립 아이콘(clip.svg)을 붙인다.
 * - 아이콘은 그림이지만 화면 낭독기가 읽도록 alt 를 둔다.
 */
export default function PostTitleBadges({ post }: Props) {
  return (
    <>
      {post.commentCnt > 0 && <span className="comment-badge">[{post.commentCnt}]</span>}
      {post.hasFile && (
        <img src={clipImg} alt="첨부 파일" title="첨부 파일" className="file-badge" width={16} height={16} />
      )}
    </>
  );
}
