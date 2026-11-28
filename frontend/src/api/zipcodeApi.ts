import { zipcodeClient } from './client';
import type { Address, Paging } from '../types/board';

interface ApiResponse<T> {
  success: boolean;
  message: string;
  data: T;
}

/** 도로명 + 건물번호 또는 동·리 + 지번으로 주소를 찾는다. (예: 세종대로 209, 세종로 77-6) */
export async function searchAddresses(keyword: string, page: number, size = 10): Promise<Paging<Address>> {
  const res = await zipcodeClient.get<ApiResponse<Paging<Address>>>('/addresses', {
    params: { keyword, page, size },
  });
  return res.data.data;
}
