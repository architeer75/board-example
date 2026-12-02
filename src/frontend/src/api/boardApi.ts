import client from './client';
import { fileNameFromDisposition, saveBlob, todayYmd } from '../utils/download';
import type {
  BoardComment,
  CommentForm,
  Paging,
  Post,
  PostForm,
  SearchType,
  SortKey,
  SortOrder,
} from '../types/board';

interface ApiResponse<T> {
  success: boolean;
  message: string;
  data: T;
}

export interface PostSearchParams {
  page: number;
  size: number;
  searchType: SearchType;
  keyword: string;
  sort: SortKey;
  order: SortOrder;
}

/** 검색 조건·정렬 쿼리 (목록 조회와 엑셀 다운로드가 같이 쓴다) */
function toSearchQuery(params: Omit<PostSearchParams, 'page' | 'size'>): Record<string, string | number> {
  const query: Record<string, string | number> = {
    sort: params.sort,
    order: params.order,
  };
  if (params.keyword) {
    query.keyword = params.keyword;
    if (params.searchType) {
      query.searchType = params.searchType;
    }
  }
  return query;
}

export async function fetchPosts(params: PostSearchParams): Promise<Paging<Post>> {
  const query = { ...toSearchQuery(params), page: params.page, size: params.size };
  const res = await client.get<ApiResponse<Paging<Post>>>('/posts', { params: query });
  return res.data.data;
}

/**
 * 검색 조건·정렬에 맞는 게시글 전체(페이지 무관, 붙박이글 포함)를 엑셀로 내려받는다.
 * 파일명은 서버가 정한다. (게시글_엑셀_다운로드_yyyyMMdd.xlsx)
 */
export async function downloadPostsExcel(params: Omit<PostSearchParams, 'page' | 'size'>): Promise<void> {
  const res = await client.get<Blob>('/posts/excel', {
    params: toSearchQuery(params),
    responseType: 'blob',
    timeout: 300000,
  });
  const fileName =
    fileNameFromDisposition(res.headers['content-disposition'] as string | undefined) ??
    `게시글_엑셀_다운로드_${todayYmd()}.xlsx`;
  saveBlob(res.data, fileName);
}

/** [관리자] 게시글 엑셀 업로드 양식을 내려받는다. (게시글_엑셀_업로드_양식.xlsx) */
export async function downloadPostExcelTemplate(): Promise<void> {
  const res = await client.get<Blob>('/posts/excel/template', { responseType: 'blob', timeout: 60000 });
  const fileName =
    fileNameFromDisposition(res.headers['content-disposition'] as string | undefined) ?? '게시글_엑셀_업로드_양식.xlsx';
  saveBlob(res.data, fileName);
}

/** 엑셀 업로드 진행 상황 (총 total 개 중 processed 개 처리, percent %) */
export interface ExcelUploadProgress {
  processed: number;
  total: number;
  percent: number;
}

/** 서버가 보내는 진행 상황 한 줄 (application/x-ndjson) */
interface ExcelUploadEvent {
  type: 'progress' | 'done' | 'error';
  processed?: number;
  total?: number;
  percent?: number;
  code?: string;
  message?: string;
}

/**
 * [관리자] 엑셀 파일의 게시글을 일괄 등록한다.
 *  - 검증에 실패하면 서버가 400 JSON 오류(errors[] 에 행·열·메시지)로 응답하고 axios 오류로 던진다. (toFieldErrors)
 *  - 검증을 통과하면 서버가 진행 상황을 한 줄씩 보내므로, 받는 도중(onDownloadProgress)에 완성된 줄마다 onProgress 를 부른다.
 *  - 등록 도중 서버 오류는 {"type":"error"} 줄로 오며 Error 로 던진다. (서버에서 모두 롤백된다)
 * @returns 완료 결과 (등록 건수)
 */
export async function uploadPostsExcel(
  file: File,
  onProgress: (progress: ExcelUploadProgress) => void,
): Promise<ExcelUploadProgress> {
  const body = new FormData();
  body.append('file', file);

  const state = { consumed: 0, done: null as ExcelUploadProgress | null, failure: null as string | null };
  // 지금까지 받은 본문에서 아직 읽지 않은 완성된 줄(\n 으로 끝난 줄)만 처리한다.
  const consume = (text: string) => {
    let end = text.indexOf('\n', state.consumed);
    while (end !== -1) {
      const line = text.slice(state.consumed, end).trim();
      state.consumed = end + 1;
      end = text.indexOf('\n', state.consumed);
      if (!line) {
        continue;
      }
      const event = JSON.parse(line) as ExcelUploadEvent;
      if (event.type === 'error') {
        state.failure = event.message ?? '엑셀 업로드 중 오류가 발생했습니다.';
        continue;
      }
      const progress = { processed: event.processed ?? 0, total: event.total ?? 0, percent: event.percent ?? 0 };
      if (event.type === 'done') {
        state.done = progress;
      }
      onProgress(progress);
    }
  };

  const res = await client.post<string>('/posts/excel/upload', body, {
    headers: { 'Content-Type': 'multipart/form-data' },
    responseType: 'text',
    timeout: 300000,
    // 업로드 진행률 창(ExcelUpload)이 따로 있으므로 화면 가운데 로딩 표시는 띄우지 않는다.
    showLoading: false,
    onDownloadProgress: (e) => {
      const xhr = e.event?.target as XMLHttpRequest | undefined;
      if (xhr && typeof xhr.responseText === 'string') {
        consume(xhr.responseText);
      }
    },
  });
  consume(typeof res.data === 'string' ? res.data : '');

  if (state.failure) {
    throw new Error(state.failure);
  }
  if (!state.done) {
    throw new Error('업로드 결과를 받지 못했습니다. 목록을 새로 고쳐 등록 여부를 확인해 주세요.');
  }
  return state.done;
}

/** 붙박이글 목록 (검색·페이지와 무관하게 모든 페이지 맨 위에 보여 준다) */
export async function fetchPinnedPosts(): Promise<Post[]> {
  const res = await client.get<ApiResponse<Post[]>>('/posts/pinned');
  return res.data.data;
}

export async function fetchPost(postId: number): Promise<Post> {
  const res = await client.get<ApiResponse<Post>>(`/posts/${postId}`);
  return res.data.data;
}

/** 첨부 파일이 있으면 multipart/form-data, 없으면 JSON 으로 등록한다. */
export async function createPost(form: PostForm, files: File[] = []): Promise<Post> {
  if (files.length === 0) {
    const res = await client.post<ApiResponse<Post>>('/posts', form);
    return res.data.data;
  }
  const body = new FormData();
  body.append('title', form.title);
  body.append('content', form.content);
  if (form.pinned !== undefined) {
    body.append('pinned', String(form.pinned));
  }
  if (form.parentPostId !== undefined) {
    body.append('parentPostId', String(form.parentPostId));
  }
  if (form.secret !== undefined) {
    body.append('secret', String(form.secret));
  }
  if (form.secretPassword !== undefined) {
    body.append('secretPassword', form.secretPassword);
  }
  files.forEach((file) => body.append('files', file));
  // Content-Type 을 multipart 로 바꿔야 axios 가 FormData 를 JSON 으로 바꾸지 않는다. (boundary 는 브라우저가 붙인다)
  const res = await client.post<ApiResponse<Post>>('/posts', body, {
    headers: { 'Content-Type': 'multipart/form-data' },
    timeout: 120000,
  });
  return res.data.data;
}

/** 첨부 파일 다운로드 주소 (a 태그로 이동하므로 CORS 와 무관) */
export function fileDownloadUrl(postId: number, fileId: number): string {
  return `${client.defaults.baseURL}/posts/${postId}/files/${fileId}`;
}

export async function updatePost(postId: number, form: PostForm): Promise<Post> {
  const res = await client.put<ApiResponse<Post>>(`/posts/${postId}`, form);
  return res.data.data;
}

/**
 * 비밀글 비밀번호 확인. 맞으면 서버가 이 로그인 세션 동안 그 글(상세·댓글·첨부 파일)을 열어 둔다.
 * 틀리면 403 SECRET_PASSWORD_MISMATCH
 */
export async function verifySecretPassword(postId: number, password: string): Promise<void> {
  await client.post(`/posts/${postId}/secret/verify`, { password });
}

/** 게시글 삭제 (논리 삭제 : 목록·상세에서 보이지 않게 된다. 댓글·첨부 파일은 서버에 남는다) */
export async function deletePost(postId: number): Promise<void> {
  await client.delete(`/posts/${postId}`);
}

/** 여러 건 삭제 결과 : requested = 요청 건수, deleted = 실제 삭제 건수 (그사이 이미 삭제된 글은 빠진다) */
export interface DeletePostsResult {
  requested: number;
  deleted: number;
}

/** [관리자] 게시글 여러 건을 한 번에 삭제한다. (논리 삭제) */
export async function deletePosts(postIds: number[]): Promise<DeletePostsResult> {
  const res = await client.post<ApiResponse<DeletePostsResult>>('/posts/delete', { postIds });
  return res.data.data;
}

export async function fetchComments(postId: number): Promise<BoardComment[]> {
  const res = await client.get<ApiResponse<BoardComment[]>>(`/posts/${postId}/comments`);
  return res.data.data;
}

export async function createComment(postId: number, form: CommentForm): Promise<BoardComment> {
  const res = await client.post<ApiResponse<BoardComment>>(`/posts/${postId}/comments`, form);
  return res.data.data;
}

export async function updateComment(
  postId: number,
  commentId: number,
  form: CommentForm,
): Promise<BoardComment> {
  const res = await client.put<ApiResponse<BoardComment>>(
    `/posts/${postId}/comments/${commentId}`,
    form,
  );
  return res.data.data;
}

export async function deleteComment(postId: number, commentId: number): Promise<void> {
  await client.delete(`/posts/${postId}/comments/${commentId}`);
}
