import { useState } from 'react';
import defaultPhoto from '../assets/images/default-photo.png';

interface Props {
  /** 사진 주소 (서버 사진 주소 또는 미리보기 blob: 주소). 없으면 기본 사진 */
  src?: string | null;
  alt: string;
}

/**
 * 회원 사진 (증명 사진 비율 3:4 상자에 꽉 차게 보여 준다)
 * - 기본 사진(사람 실루엣)은 서버가 사진을 올리지 않은 회원에게 넣는 그림과 같은 파일이다.
 *   (src/frontend/tools/make_default_photo.py 가 src/main/resources/image/default-photo.png 와 함께 만든다)
 * - 사진을 받지 못하면(로그아웃, 네트워크 오류 등) 깨진 그림 대신 기본 사진을 보여 준다.
 */
export default function UserPhoto({ src, alt }: Props) {
  const [failedSrc, setFailedSrc] = useState<string | null>(null);
  const shown = src && src !== failedSrc ? src : defaultPhoto;
  return <img className="user-photo" src={shown} alt={alt} onError={() => setFailedSrc(src ?? null)} />;
}
