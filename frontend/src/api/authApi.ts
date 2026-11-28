import { authClient } from './client';
import type { LoginUser } from '../types/board';

interface ApiResponse<T> {
  success: boolean;
  message: string;
  data: T;
}

/**
 * 로그인. rememberMe(로그인 상태 유지)면 서버가 자동 로그인 쿠키(BOARD_REMEMBER_ME, HttpOnly)를 내려 준다.
 * 세션이 끊겨도 다음 API 요청에서 서버가 이 쿠키로 다시 로그인하므로 화면은 따로 할 일이 없다.
 */
export async function login(userId: string, password: string, rememberMe = false): Promise<LoginUser> {
  const res = await authClient.post<ApiResponse<LoginUser>>('/login', { userId, password, rememberMe });
  return res.data.data;
}

/** 관리자 로그인(어드민). 관리자가 아니면 403 ADMIN_ONLY 로 실패하고 세션을 만들지 않는다. 자동 로그인 쿠키는 발급하지 않는다. */
export async function adminLogin(userId: string, password: string): Promise<LoginUser> {
  const res = await authClient.post<ApiResponse<LoginUser>>('/admin/login', { userId, password });
  return res.data.data;
}

/** 로그아웃. 서버가 로그인 세션과 자동 로그인 토큰(쿠키)을 함께 없앤다. */
export async function logout(): Promise<void> {
  await authClient.post('/logout');
}

/** 현재 로그인 세션의 사용자. 세션이 없거나 만료되면 401 로 실패한다. */
export async function fetchMe(): Promise<LoginUser> {
  const res = await authClient.get<ApiResponse<LoginUser>>('/me');
  return res.data.data;
}
