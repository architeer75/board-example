import { useState } from 'react';
import { toErrorMessage } from '../api/client';
import { useObjectUrl } from '../utils/photo';
import Modal from './Modal';
import PhotoInput from './PhotoInput';
import UserPhoto from './UserPhoto';

interface Props {
  /** 지금 저장된 사진 주소 (utils/photo.ts userPhotoUrl) */
  src: string;
  alt: string;
  /** 고른 사진을 바로 저장한다. (PUT .../photo) 폼과 함께 저장하는 모드에서는 쓰지 않는다. */
  onSave?: (file: File) => Promise<void>;
  /** 기본 사진으로 되돌린다. (DELETE .../photo) */
  onReset: () => Promise<void>;
  /**
   * 폼과 함께 저장하는 모드 : 고른 사진을 화면(부모)이 들고 있다가 폼의 '저장' 버튼에서 올린다. (개인정보 수정)
   * 이 값을 주면 '사진 저장' 버튼을 보여 주지 않는다.
   */
  pendingFile?: File | null;
  onPendingFileChange?: (file: File | null) => void;
}

/**
 * 저장된 회원 사진을 바꾸는 상자 (개인정보 수정, 어드민 사용자 상세)
 * - 사진을 고르면 미리 보여 준다. 서버에 올리는 시점은 두 가지다.
 *   - 바로 저장 (어드민 사용자 상세) : '사진 저장'을 누르면 다른 입력 칸과 따로 바로 올린다.
 *   - 폼과 함께 저장 (개인정보 수정, onPendingFileChange) : 폼 아래 '저장' 버튼이 다른 칸과 함께 올린다.
 *     (사진 칸이 폼 안에 있어 사용자는 아래 '저장'을 누르므로, 따로 '사진 저장'을 두면 사진만 저장되지 않는다)
 * - '기본 사진으로'는 확인을 받은 뒤 사람 실루엣 사진으로 되돌린다.
 */
export default function UserPhotoEditor({ src, alt, onSave, onReset, pendingFile, onPendingFileChange }: Props) {
  const [ownFile, setOwnFile] = useState<File | null>(null);
  const deferred = onPendingFileChange !== undefined;
  const file = deferred ? (pendingFile ?? null) : ownFile;
  const setFile = deferred ? onPendingFileChange : setOwnFile;
  const preview = useObjectUrl(file);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [confirmReset, setConfirmReset] = useState(false);

  const run = async (action: () => Promise<void>, done: string) => {
    setBusy(true);
    setError('');
    setNotice('');
    try {
      await action();
      setFile(null);
      setNotice(done);
    } catch (err) {
      setError(toErrorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const select = (selected: File) => {
    setFile(selected);
    setError('');
    setNotice('');
  };

  return (
    <div className="photo-field">
      <UserPhoto src={preview ?? src} alt={alt} />
      <div className="photo-field-body">
        <div className="photo-actions">
          {file ? (
            <>
              {!deferred && onSave && (
                <button
                  type="button"
                  className="btn primary"
                  onClick={() => void run(() => onSave(file), '사진이 저장되었습니다.')}
                  disabled={busy}
                >
                  사진 저장
                </button>
              )}
              <button type="button" className="btn" onClick={() => setFile(null)} disabled={busy}>
                {deferred ? '선택 취소' : '취소'}
              </button>
            </>
          ) : (
            <>
              <PhotoInput onSelect={select} label="사진 바꾸기" disabled={busy} />
              <button type="button" className="btn" onClick={() => setConfirmReset(true)} disabled={busy}>
                기본 사진으로
              </button>
            </>
          )}
        </div>
        <span className="field-help">
          {file
            ? `${file.name} (미리보기) — ${deferred ? "아래 '저장' 버튼을 누르면" : "'사진 저장'을 눌러야"} 바뀝니다.`
            : 'PNG, JPG 파일 (최대 10MB)'}
        </span>
        {notice && (
          <span className="photo-notice" role="status">
            {notice}
          </span>
        )}
        {error && (
          <span className="field-error" role="alert">
            {error}
          </span>
        )}
      </div>

      {confirmReset && (
        <Modal title="기본 사진으로" onClose={() => setConfirmReset(false)}>
          <p>사진을 기본 사진으로 되돌리시겠습니까?</p>
          <div className="modal-actions">
            <button type="button" className="btn" onClick={() => setConfirmReset(false)}>
              아니오
            </button>
            <button
              type="button"
              className="btn primary"
              onClick={() => {
                setConfirmReset(false);
                void run(onReset, '기본 사진으로 되돌렸습니다.');
              }}
              autoFocus
            >
              예
            </button>
          </div>
        </Modal>
      )}
    </div>
  );
}
