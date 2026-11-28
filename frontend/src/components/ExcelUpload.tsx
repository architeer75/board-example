import { useCallback, useRef, useState } from 'react';
import type { ChangeEvent } from 'react';
import { downloadPostExcelTemplate, uploadPostsExcel } from '../api/boardApi';
import type { ExcelUploadProgress } from '../api/boardApi';
import { toErrorMessage, toFieldErrors } from '../api/client';
import type { ApiFieldError } from '../api/client';
import excelUploadImg from '../assets/images/excel-upload.svg';
import { formatFileSize } from '../utils/format';
import Modal from './Modal';

/**
 * [관리자] 게시글 엑셀 업로드 (일괄 등록)
 *  - 양식 다운로드 링크 → 사용자가 양식에 게시글을 채운다.
 *  - 엑셀 업로드 버튼 → 파일 선택 → "일괄 등록하시겠습니까?" 확인(예/아니오) → 업로드
 *  - 업로드 중에는 서버가 보내는 진행 상황을 "총 N개 중 M개 처리 중 (P% 완료)" 와 진행 막대로 보여 준다.
 *  - 검증 오류는 행·열·내용 표로 보여 준다. (서버가 모든 행의 오류를 한 번에 알려 준다)
 * 권한은 서버가 최종 판단한다. (관리자가 아니면 403 ADMIN_ONLY)
 */

type Phase =
  | { kind: 'idle' }
  | { kind: 'confirm'; file: File }
  | { kind: 'uploading'; file: File; progress: ExcelUploadProgress | null }
  | { kind: 'done'; progress: ExcelUploadProgress }
  | { kind: 'error'; message: string; errors: ApiFieldError[] };

const XLSX_ACCEPT = '.xlsx,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet';

interface Props {
  /** 등록을 마친 뒤 목록을 다시 불러온다. */
  onUploaded: () => void;
}

export default function ExcelUpload({ onUploaded }: Props) {
  const inputRef = useRef<HTMLInputElement>(null);
  const [phase, setPhase] = useState<Phase>({ kind: 'idle' });
  const [templateLoading, setTemplateLoading] = useState(false);

  const close = useCallback(() => setPhase({ kind: 'idle' }), []);

  const downloadTemplate = async () => {
    setTemplateLoading(true);
    try {
      await downloadPostExcelTemplate();
    } catch (e) {
      setPhase({ kind: 'error', message: toErrorMessage(e), errors: [] });
    } finally {
      setTemplateLoading(false);
    }
  };

  const pickFile = (e: ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = ''; // 같은 파일을 고쳐서 다시 고를 수 있도록 초기화
    if (!file) {
      return;
    }
    if (!file.name.toLowerCase().endsWith('.xlsx')) {
      setPhase({ kind: 'error', message: '엑셀(.xlsx) 파일만 업로드할 수 있습니다.', errors: [] });
      return;
    }
    setPhase({ kind: 'confirm', file });
  };

  const upload = async (file: File) => {
    setPhase({ kind: 'uploading', file, progress: null });
    try {
      const result = await uploadPostsExcel(file, (progress) => setPhase({ kind: 'uploading', file, progress }));
      setPhase({ kind: 'done', progress: result });
      onUploaded();
    } catch (e) {
      setPhase({ kind: 'error', message: toErrorMessage(e), errors: toFieldErrors(e) });
    }
  };

  return (
    <>
      <button
        type="button"
        className="link-button"
        onClick={() => void downloadTemplate()}
        disabled={templateLoading}
        title="게시글 일괄 등록용 엑셀 양식(.xlsx)을 내려받습니다."
      >
        {templateLoading ? '양식 받는 중…' : '양식 다운로드'}
      </button>
      <button
        type="button"
        className="btn with-icon"
        onClick={() => inputRef.current?.click()}
        disabled={phase.kind === 'uploading'}
      >
        <img src={excelUploadImg} alt="" className="icon" />
        엑셀 업로드
      </button>
      <input ref={inputRef} type="file" accept={XLSX_ACCEPT} onChange={pickFile} hidden />

      {phase.kind !== 'idle' && <UploadDialog phase={phase} onClose={close} onConfirm={upload} />}
    </>
  );
}

interface DialogProps {
  phase: Exclude<Phase, { kind: 'idle' }>;
  onClose: () => void;
  onConfirm: (file: File) => void;
}

const TITLES: Record<DialogProps['phase']['kind'], string> = {
  confirm: '엑셀 업로드',
  uploading: '엑셀 업로드 중',
  done: '엑셀 업로드 완료',
  error: '엑셀 업로드 실패',
};

function UploadDialog({ phase, onClose, onConfirm }: DialogProps) {
  // 업로드 중에는 닫을 수 없다. (Esc 무시)
  return (
    <Modal title={TITLES[phase.kind]} alert={phase.kind === 'error'} onClose={phase.kind === 'uploading' ? undefined : onClose}>

        {phase.kind === 'confirm' && (
          <>
            <p className="modal-file">
              <strong>{phase.file.name}</strong> <span className="muted">({formatFileSize(phase.file.size)})</span>
            </p>
            <p>해당 엑셀 파일을 업로드하여 일괄 등록하시겠습니까?</p>
            <div className="modal-actions">
              <button type="button" className="btn" onClick={onClose}>
                아니오
              </button>
              <button type="button" className="btn primary" onClick={() => onConfirm(phase.file)} autoFocus>
                예
              </button>
            </div>
          </>
        )}

        {phase.kind === 'uploading' && <UploadProgress progress={phase.progress} />}

        {phase.kind === 'done' && (
          <>
            <UploadProgress progress={phase.progress} done />
            <p>게시글 {phase.progress.processed.toLocaleString()}개를 등록했습니다.</p>
            <div className="modal-actions">
              <button type="button" className="btn primary" onClick={onClose} autoFocus>
                확인
              </button>
            </div>
          </>
        )}

        {phase.kind === 'error' && (
          <>
            <p className="form-error">{phase.message}</p>
            {phase.errors.length > 0 && (
              <div className="upload-errors">
                <table>
                  <caption className="sr-only">엑셀 업로드 오류 목록</caption>
                  <thead>
                    <tr>
                      <th scope="col">행</th>
                      <th scope="col">항목</th>
                      <th scope="col">오류 내용</th>
                    </tr>
                  </thead>
                  <tbody>
                    {phase.errors.map((e, i) => (
                      <tr key={`${e.row ?? ''}-${e.field}-${i}`}>
                        <td className="col-row">{e.row != null ? `${e.row}행` : '-'}</td>
                        <td className="col-field">{e.field}</td>
                        <td>{e.message}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
            <div className="modal-actions">
              <button type="button" className="btn primary" onClick={onClose} autoFocus>
                확인
              </button>
            </div>
          </>
        )}
    </Modal>
  );
}

/** 진행 막대와 "총 N개 중 M개 처리 중 (P% 완료)" 문구. 서버 첫 응답 전에는 파일 확인 중으로 보여 준다. */
function UploadProgress({ progress, done = false }: { progress: ExcelUploadProgress | null; done?: boolean }) {
  const percent = progress?.percent ?? 0;
  return (
    <div className="upload-progress">
      <div
        className={progress ? 'progress-track' : 'progress-track indeterminate'}
        role="progressbar"
        aria-label="엑셀 업로드 진행률"
        aria-valuemin={0}
        aria-valuemax={100}
        aria-valuenow={progress ? percent : undefined}
      >
        <div className="progress-bar" style={{ width: progress ? `${percent}%` : undefined }} />
      </div>
      <p className="progress-text" aria-live="polite">
        {!progress
          ? '파일을 업로드하고 내용을 검증하는 중입니다…'
          : `총 ${progress.total.toLocaleString()}개 중 ${progress.processed.toLocaleString()}개 ${done ? '처리 완료' : '처리 중'} (${percent}% 완료)`}
      </p>
    </div>
  );
}
