import { useEffect, useState } from 'react';
import { apiUrl } from '../api/client';
import { MAX_PHOTO_BYTES } from '../types/board';

/** 올릴 수 있는 사진 확장자 (서버 UserPhotoSupport.EXTENSIONS 와 같다) */
const PHOTO_EXTENSIONS = ['png', 'jpg', 'jpeg'];

/** 파일 선택 창에 보여 줄 형식 (input accept) */
export const PHOTO_ACCEPT = '.png,.jpg,.jpeg,image/png,image/jpeg';

/**
 * 회원 사진 주소. 사진 버전(마지막 수정 시각)을 붙여 사진이 바뀌면 주소가 달라지게 한다.
 * 서버는 사진을 1일 동안 브라우저에 캐시하게 하므로, 버전이 같으면 다시 받지 않는다.
 * 같은 화면에서 잇달아 바꾸면 버전(초 단위)이 같을 수 있으므로 화면이 세는 번호(local)를 더 붙인다.
 */
export function userPhotoUrl(userId: string, photoVersion: number, local = 0): string {
  const version = local ? `${photoVersion}-${local}` : `${photoVersion}`;
  return apiUrl(`/api/user/v1/users/${encodeURIComponent(userId)}/photo?v=${version}`);
}

/**
 * 고른 사진 파일을 미리 검사한다. (최종 검증은 서버 : 확장자, 크기, 파일 내용)
 * @returns 오류 안내 문구, 문제가 없으면 null
 */
export function checkPhotoFile(file: File): string | null {
  const dot = file.name.lastIndexOf('.');
  const extension = dot >= 0 ? file.name.slice(dot + 1).toLowerCase() : '';
  if (!PHOTO_EXTENSIONS.includes(extension)) {
    return '사진은 PNG, JPG 파일만 올릴 수 있습니다.';
  }
  if (file.size === 0) {
    return '빈 파일은 올릴 수 없습니다.';
  }
  if (file.size > MAX_PHOTO_BYTES) {
    return `사진은 최대 ${MAX_PHOTO_BYTES / 1024 / 1024}MB까지 올릴 수 있습니다.`;
  }
  return null;
}

/**
 * 고른 파일의 미리보기 주소(blob:)를 만든다. 파일이 바뀌거나 화면을 떠나면 주소를 해제해 메모리를 돌려준다.
 * @returns 미리보기 주소, 파일이 없으면 null
 */
export function useObjectUrl(file: File | null): string | null {
  const [url, setUrl] = useState<string | null>(null);
  useEffect(() => {
    if (!file) {
      setUrl(null);
      return;
    }
    const objectUrl = URL.createObjectURL(file);
    setUrl(objectUrl);
    return () => URL.revokeObjectURL(objectUrl);
  }, [file]);
  return url;
}
