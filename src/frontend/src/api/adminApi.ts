import { adminClient } from './client';
import type { AdminUser, AdminUserSortKey, AdminUserUpdate, Paging, SortOrder, UserRole, UserStatus } from '../types/board';

interface ApiResponse<T> {
  success: boolean;
  message: string;
  data: T;
}

export interface AdminUserSearchParams {
  page: number;
  size: number;
  /** 아이디·사용자 이름·이메일 : 각각 부분 일치, 넣은 조건을 모두 만족하는 사용자를 찾는다. 빈 값이면 조건 없음 */
  userId: string;
  userName: string;
  email: string;
  /** 빈 값이면 전체 */
  userRole: UserRole | '';
  /** 빈 값이면 전체 */
  userStatus: UserStatus | '';
  sort: AdminUserSortKey;
  order: SortOrder;
}

/** [어드민] 사용자 목록 (가입일 내림차순). 빈 조건은 보내지 않는다. */
export async function fetchAdminUsers(params: AdminUserSearchParams): Promise<Paging<AdminUser>> {
  const query: Record<string, string | number> = {
    page: params.page,
    size: params.size,
    sort: params.sort,
    order: params.order,
  };
  for (const key of ['userId', 'userName', 'email'] as const) {
    if (params[key]) {
      query[key] = params[key];
    }
  }
  if (params.userRole) {
    query.userRole = params.userRole;
  }
  if (params.userStatus) {
    query.userStatus = params.userStatus;
  }
  const res = await adminClient.get<ApiResponse<Paging<AdminUser>>>('/users', { params: query });
  return res.data.data;
}

const userPath = (userId: string) => `/users/${encodeURIComponent(userId)}`;

export async function fetchAdminUser(userId: string): Promise<AdminUser> {
  const res = await adminClient.get<ApiResponse<AdminUser>>(userPath(userId));
  return res.data.data;
}

/** 권한·상태 변경. 정상(ACTIVE)으로 바꾸면 서버가 로그인 실패 횟수를 0 으로 돌린다. */
export async function updateAdminUser(userId: string, body: AdminUserUpdate): Promise<AdminUser> {
  const res = await adminClient.put<ApiResponse<AdminUser>>(userPath(userId), body);
  return res.data.data;
}

/** 잠금 해제 (잠긴 사용자가 아니면 409 USER_NOT_LOCKED) */
export async function unlockAdminUser(userId: string): Promise<AdminUser> {
  const res = await adminClient.post<ApiResponse<AdminUser>>(`${userPath(userId)}/unlock`);
  return res.data.data;
}

/** 사용자 사진 변경 (multipart, photo 파트). 사진 보기는 회원 API 주소(utils/photo.ts userPhotoUrl)를 쓴다. */
export async function changeAdminUserPhoto(userId: string, photo: File): Promise<AdminUser> {
  const body = new FormData();
  body.append('photo', photo);
  const res = await adminClient.put<ApiResponse<AdminUser>>(`${userPath(userId)}/photo`, body, {
    // Content-Type 을 multipart 로 바꿔야 axios 가 FormData 를 JSON 으로 바꾸지 않는다. (boundary 는 브라우저가 붙인다)
    headers: { 'Content-Type': 'multipart/form-data' },
  });
  return res.data.data;
}

/** 사용자 사진을 기본 사진(사람 실루엣)으로 되돌린다. */
export async function resetAdminUserPhoto(userId: string): Promise<AdminUser> {
  const res = await adminClient.delete<ApiResponse<AdminUser>>(`${userPath(userId)}/photo`);
  return res.data.data;
}
