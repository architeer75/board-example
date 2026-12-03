import { useTheme } from '../utils/theme';

/**
 * 라이트 / 다크 모드 전환 스위치 (머리글 오른쪽 끝, 일반 게시판·어드민 공통)
 *
 * - 해·달 아이콘이 든 손잡이가 좌우로 미끄러지는 작은 알약 모양 스위치다. 부가 기능이므로 머리글 위에서
 *   반투명하게 보이고, 마우스를 올리거나 키보드로 고를 때만 조금 또렷해진다.
 * - 접근성 : role="switch" + aria-checked(다크 모드 켜짐 여부), 스크린 리더용 이름은 aria-label.
 * - 아이콘은 currentColor 를 쓰는 인라인 SVG 라 모드별 색을 CSS 로 바꾼다. (이미지 파일 두 벌이 필요 없다)
 */
export default function ThemeToggle() {
  const [theme, toggle] = useTheme();
  const dark = theme === 'dark';
  const label = dark ? '라이트 모드로 바꾸기' : '다크 모드로 바꾸기';

  return (
    <button
      type="button"
      role="switch"
      aria-checked={dark}
      aria-label={label}
      title={label}
      className={dark ? 'theme-toggle dark' : 'theme-toggle'}
      onClick={toggle}
    >
      {/* 트랙 양쪽의 흐린 아이콘 : 손잡이가 없는 쪽에 반대 모드를 보여 준다. */}
      <span className="theme-toggle-track" aria-hidden="true">
        <SunIcon />
        <MoonIcon />
      </span>
      <span className="theme-toggle-thumb" aria-hidden="true">
        {dark ? <MoonIcon /> : <SunIcon />}
      </span>
    </button>
  );
}

function SunIcon() {
  return (
    <svg viewBox="0 0 24 24" width="12" height="12" fill="none" stroke="currentColor" strokeWidth="2.2"
      strokeLinecap="round">
      <circle cx="12" cy="12" r="4.2" fill="currentColor" stroke="none" />
      <path d="M12 2.5v2.2M12 19.3v2.2M2.5 12h2.2M19.3 12h2.2M5.3 5.3l1.6 1.6M17.1 17.1l1.6 1.6M5.3 18.7l1.6-1.6M17.1 6.9l1.6-1.6" />
    </svg>
  );
}

function MoonIcon() {
  return (
    <svg viewBox="0 0 24 24" width="12" height="12" fill="currentColor">
      <path d="M20.5 14.6A8.5 8.5 0 0 1 9.4 3.5a8.5 8.5 0 1 0 11.1 11.1Z" />
    </svg>
  );
}
