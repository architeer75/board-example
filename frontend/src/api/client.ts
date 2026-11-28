import axios from 'axios';
import type { AxiosInstance } from 'axios';
import { currentScreenId } from '../screens';
import { beginLoading, endLoading } from './loading';

declare module 'axios' {
  interface AxiosRequestConfig {
    /** false 면 화면 가운데 로딩 표시(GlobalLoading)를 띄우지 않는다. 자체 진행 표시가 있는 요청에 쓴다. (기본 true) */
    showLoading?: boolean;
  }
}

/** 로딩 표시를 시작한 요청. 응답·오류를 받으면 꼭 한 번만 끝낸다. */
const loadingRequests = new WeakSet<object>();

function finishLoading(config: object | undefined): void {
  if (config && loadingRequests.delete(config)) {
    endLoading();
  }
}

const baseUrl = (import.meta.env.VITE_API_BASE_URL as string | undefined) ?? '';

/**
 * axios 를 거치지 않고 브라우저가 바로 부르는 API 주소 (img 태그의 회원 사진 등).
 * 개발 서버(9090)에서는 백엔드(8080) 주소를 붙인다. 세션 쿠키는 같은 사이트(localhost)이므로 함께 간다.
 */
export function apiUrl(path: string): string {
  return `${baseUrl}${path}`;
}

/** 화면 ID 요청 헤더 (서버 HttpInterceptor.SCREEN_ID_HEADER) */
const SCREEN_ID_HEADER = 'X-Screen-Id';

/** 입력값 검증 오류 한 건. 엑셀 업로드 오류는 row(엑셀 행 번호)가 있고 field 는 열 이름이다. */
export interface ApiFieldError {
  row?: number;
  field: string;
  message: string;
}

interface ApiErrorBody {
  code?: string;
  message?: string;
  errors?: ApiFieldError[];
}

/** 로그인 세션이 없거나 만료되어 401 을 받았을 때 실행할 처리 (App 이 등록한다) */
type UnauthorizedHandler = (message: string) => void;
let unauthorizedHandler: UnauthorizedHandler | null = null;

export function setUnauthorizedHandler(handler: UnauthorizedHandler | null): void {
  unauthorizedHandler = handler;
}

/**
 * API 클라이언트를 만든다.
 *  - withCredentials : 개발 서버(9090)가 백엔드(8080)를 직접 호출해도 세션 쿠키(JSESSIONID)를 주고받는다.
 *  - 401(LOGIN_REQUIRED / SESSION_EXPIRED) 이면 서버 메시지와 함께 로그인 화면으로 보낸다.
 *    로그인 요청 자체의 401(LOGIN_FAILED)은 로그인 화면이 직접 보여 준다.
 *  - 요청 중에는 화면 가운데 로딩 표시(GlobalLoading)를 띄운다. (showLoading: false 로 끌 수 있다)
 */
function createClient(path: string, skipUnauthorizedHandler = false): AxiosInstance {
  const instance = axios.create({
    baseURL: `${baseUrl}${path}`,
    timeout: 10000,
    withCredentials: true,
    headers: { 'Content-Type': 'application/json' },
  });
  // 요청을 보낸 화면의 ID 를 붙인다. (서버 요청/응답 로그의 Screen ID)
  instance.interceptors.request.use((config) => {
    const screenId = currentScreenId();
    if (screenId) {
      config.headers.set(SCREEN_ID_HEADER, screenId);
    }
    return config;
  });
  // 로딩 표시 : 요청을 보내면 시작하고, 응답·오류(시간 초과·취소 포함)를 받으면 끝낸다.
  instance.interceptors.request.use((config) => {
    if (config.showLoading !== false) {
      loadingRequests.add(config);
      beginLoading();
    }
    return config;
  });
  instance.interceptors.response.use(
    (response) => {
      finishLoading(response.config);
      return response;
    },
    (error: unknown) => {
      finishLoading(axios.isAxiosError(error) ? error.config : undefined);
      return Promise.reject(error);
    },
  );
  instance.interceptors.response.use(undefined, async (error: unknown) => {
    await parseErrorBody(error);
    if (
      !skipUnauthorizedHandler &&
      axios.isAxiosError(error) &&
      error.response?.status === 401 &&
      unauthorizedHandler
    ) {
      unauthorizedHandler(toErrorMessage(error));
    }
    return Promise.reject(error);
  });
  return instance;
}

/**
 * 파일 다운로드(responseType: 'blob') 요청이 실패하면 서버의 JSON 오류 본문도 Blob 으로 오고,
 * 엑셀 업로드(responseType: 'text') 요청이 실패하면 문자열로 온다.
 * 다른 요청과 똑같이 toErrorMessage 로 메시지를 꺼낼 수 있도록 JSON 객체로 바꿔 둔다.
 */
async function parseErrorBody(error: unknown): Promise<void> {
  if (!axios.isAxiosError(error) || !error.response) {
    return;
  }
  const data: unknown = error.response.data;
  try {
    if (data instanceof Blob && data.type.includes('json')) {
      error.response.data = JSON.parse(await data.text()) as ApiErrorBody;
    } else if (typeof data === 'string' && data.trimStart().startsWith('{')) {
      error.response.data = JSON.parse(data) as ApiErrorBody;
    }
  } catch {
    // 해석할 수 없으면 기본 메시지를 보여 준다.
  }
}

/** 서버가 내려준 오류 메시지를 화면에 보여줄 문자열로 변환한다. */
export function toErrorMessage(error: unknown): string {
  if (axios.isAxiosError(error)) {
    if (!error.response) {
      return '서버에 연결할 수 없습니다. 백엔드(8080)가 실행 중인지 확인하세요.';
    }
    const body = error.response.data as ApiErrorBody | undefined;
    if (body?.message) {
      // 엑셀 행별 오류(row 있음)는 목록으로 따로 보여 주므로 메시지에 붙이지 않는다. (toFieldErrors)
      const detail = body.errors
        ?.filter((e) => e.row == null)
        .map((e) => `${e.field}: ${e.message}`)
        .join(', ');
      return detail ? `${body.message} (${detail})` : body.message;
    }
  }
  if (error instanceof Error && error.message) {
    return error.message;
  }
  return '알 수 없는 오류가 발생했습니다.';
}

/** 서버 오류 응답의 오류 코드 (서버 ErrorCode, 예: EMAIL_DUPLICATED). 없으면 undefined */
export function toErrorCode(error: unknown): string | undefined {
  if (axios.isAxiosError(error)) {
    return (error.response?.data as ApiErrorBody | undefined)?.code;
  }
  return undefined;
}

/** 서버 오류 응답의 검증 오류 목록 (엑셀 업로드는 행·열별 오류). 없으면 빈 배열 */
export function toFieldErrors(error: unknown): ApiFieldError[] {
  if (axios.isAxiosError(error)) {
    const body = error.response?.data as ApiErrorBody | undefined;
    return Array.isArray(body?.errors) ? body.errors : [];
  }
  return [];
}

/** 게시판 API */
const client = createClient('/api/board/v1');

/** 로그인 API (로그인 실패 401 은 로그인 화면이 처리하므로 공통 401 처리를 하지 않는다) */
export const authClient = createClient('/api/auth/v1', true);

/** 회원 API (회원 가입은 로그인 없이 호출한다) */
export const userClient = createClient('/api/user/v1');

/** 도로명주소 검색 API (회원 가입 화면에서 로그인 없이 호출한다) */
export const zipcodeClient = createClient('/api/zipcode/v1');

/** [어드민] 관리 API (관리자만 호출한다. 아니면 403 ADMIN_ONLY) */
export const adminClient = createClient('/api/admin/v1');

export default client;
