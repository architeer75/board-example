import { userClient } from './client';
import type { MyInfoForm, SignupForm, UserInfo } from '../types/board';

interface ApiResponse<T> {
  success: boolean;
  message: string;
  data: T;
}

/**
 * 회원 가입. 서버는 기존 로그인 세션이 있으면 먼저 없앤다.
 * 사진을 고르면 multipart(가입 항목은 폼 필드, 사진은 photo 파트)로, 고르지 않으면 JSON 으로 보낸다.
 * 사진을 보내지 않으면 서버가 기본 사진(사람 실루엣)을 넣는다.
 */
export async function signup(form: SignupForm, photo: File | null): Promise<UserInfo> {
  if (!photo) {
    const res = await userClient.post<ApiResponse<UserInfo>>('/signup', form);
    return res.data.data;
  }
  const body = new FormData();
  for (const [key, value] of Object.entries(form)) {
    body.append(key, value);
  }
  body.append('photo', photo);
  const res = await userClient.post<ApiResponse<UserInfo>>('/signup', body, {
    // Content-Type 을 multipart 로 바꿔야 axios 가 FormData 를 JSON 으로 바꾸지 않는다. (boundary 는 브라우저가 붙인다)
    headers: { 'Content-Type': 'multipart/form-data' },
  });
  return res.data.data;
}

/** 회원 정보 조회 (로그인 필요) */
export async function fetchUser(userId: string): Promise<UserInfo> {
  const res = await userClient.get<ApiResponse<UserInfo>>(`/users/${encodeURIComponent(userId)}`);
  return res.data.data;
}

/**
 * 개인정보 수정 (로그인한 본인의 이메일, 주소, 비밀번호). 서버는 로그인 세션의 사용자 ID 로 바꾼다.
 * 새 주소를 고르지 않았으면 roadAddrMgtNo 를, 새 비밀번호가 없으면 비밀번호 칸들을 보내지 않는다.
 */
export async function updateMyInfo(form: MyInfoForm): Promise<UserInfo> {
  const changePassword = form.password !== '';
  const res = await userClient.put<ApiResponse<UserInfo>>('/me', {
    email: form.email,
    addressDetail: form.addressDetail,
    roadAddrMgtNo: form.roadAddrMgtNo || undefined,
    currentPassword: changePassword ? form.currentPassword : undefined,
    password: changePassword ? form.password : undefined,
    passwordConfirm: changePassword ? form.passwordConfirm : undefined,
  });
  return res.data.data;
}

/** 내 사진 변경 (multipart, photo 파트). 바뀐 회원 정보(새 photoVersion)를 돌려준다. */
export async function changeMyPhoto(photo: File): Promise<UserInfo> {
  const body = new FormData();
  body.append('photo', photo);
  const res = await userClient.put<ApiResponse<UserInfo>>('/me/photo', body, {
    // Content-Type 을 multipart 로 바꿔야 axios 가 FormData 를 JSON 으로 바꾸지 않는다. (boundary 는 브라우저가 붙인다)
    headers: { 'Content-Type': 'multipart/form-data' },
  });
  return res.data.data;
}

/** 내 사진을 기본 사진(사람 실루엣)으로 되돌린다. */
export async function resetMyPhoto(): Promise<UserInfo> {
  const res = await userClient.delete<ApiResponse<UserInfo>>('/me/photo');
  return res.data.data;
}
