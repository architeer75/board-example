import { useEffect, useId } from 'react';
import type { ReactNode } from 'react';

interface Props {
  title: string;
  /** 오류·경고 알림이면 true (스크린 리더에 바로 읽히는 alertdialog) */
  alert?: boolean;
  /** 주면 Esc 로 닫는다. 처리 중처럼 닫으면 안 될 때는 넘기지 않는다. */
  onClose?: () => void;
  children: ReactNode;
}

/** 화면 가운데 대화 상자 (확인·진행·결과 안내). 버튼은 children 의 .modal-actions 에 둔다. */
export default function Modal({ title, alert = false, onClose, children }: Props) {
  const titleId = useId();

  useEffect(() => {
    if (!onClose) {
      return;
    }
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        onClose();
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [onClose]);

  return (
    <div className="modal-backdrop">
      <div className="modal" role={alert ? 'alertdialog' : 'dialog'} aria-modal="true" aria-labelledby={titleId}>
        <h2 id={titleId}>{title}</h2>
        {children}
      </div>
    </div>
  );
}
