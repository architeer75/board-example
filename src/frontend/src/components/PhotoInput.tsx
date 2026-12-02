import { useRef, useState } from 'react';
import type { ChangeEvent } from 'react';
import { checkPhotoFile, PHOTO_ACCEPT } from '../utils/photo';

interface Props {
  /** 검사를 통과한 사진 파일을 고르면 부른다. */
  onSelect: (file: File) => void;
  /** 버튼 글자 (기본 '사진 선택') */
  label?: string;
  disabled?: boolean;
}

/**
 * 사진 파일 선택 버튼. 파일 선택 창은 PNG·JPG 만 보여 주고, 고른 파일의 확장자·크기를 먼저 검사한다.
 * (파일 선택 창의 형식 제한은 사용자가 '모든 파일'로 바꿀 수 있으므로 다시 검사한다. 최종 검증은 서버)
 */
export default function PhotoInput({ onSelect, label = '사진 선택', disabled = false }: Props) {
  const inputRef = useRef<HTMLInputElement>(null);
  const [error, setError] = useState('');

  const handleChange = (e: ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    // 같은 파일을 다시 골라도 change 가 일어나도록 비운다.
    e.target.value = '';
    if (!file) {
      return;
    }
    const message = checkPhotoFile(file);
    setError(message ?? '');
    if (!message) {
      onSelect(file);
    }
  };

  return (
    <>
      <input ref={inputRef} type="file" accept={PHOTO_ACCEPT} onChange={handleChange} hidden />
      <button type="button" className="btn" onClick={() => inputRef.current?.click()} disabled={disabled}>
        {label}
      </button>
      {error && <span className="field-error photo-error">{error}</span>}
    </>
  );
}
