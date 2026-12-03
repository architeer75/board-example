/**
 * 화면 모드 (라이트 / 다크)
 *
 * - 고른 모드는 브라우저 localStorage(board.theme)에 저장해 다음 방문에도 그대로 쓴다.
 * - 고른 적이 없으면 운영체제 설정(prefers-color-scheme)을 따르고, 운영체제 설정이 바뀌면 화면도 따라 바뀐다.
 * - 모드는 <html data-theme="light|dark"> 로 표시하고, 색은 styles.css 의 CSS 변수(:root, [data-theme='dark'])가 정한다.
 * - 첫 화면이 밝게 깜빡이지 않도록 index.html 의 인라인 스크립트가 React 보다 먼저 같은 규칙으로 data-theme 을 넣는다.
 *   (저장 키·규칙을 바꾸면 index.html 도 함께 바꾼다)
 */
import { useCallback, useEffect, useState } from 'react';

export type Theme = 'light' | 'dark';

/** 고른 모드 저장 키 (index.html 인라인 스크립트와 같은 값) */
const THEME_KEY = 'board.theme';

const DARK_QUERY = '(prefers-color-scheme: dark)';

/** 사용자가 고른 모드. 고른 적이 없거나 읽을 수 없으면 null */
function loadTheme(): Theme | null {
  try {
    const saved = localStorage.getItem(THEME_KEY);
    return saved === 'light' || saved === 'dark' ? saved : null;
  } catch {
    return null;
  }
}

function saveTheme(theme: Theme): void {
  try {
    localStorage.setItem(THEME_KEY, theme);
  } catch {
    // 저장이 막힌 환경(사생활 보호 모드 등)이면 이번 방문 동안만 유지한다.
  }
}

/** 운영체제가 다크 모드인지 */
function systemTheme(): Theme {
  return window.matchMedia?.(DARK_QUERY).matches ? 'dark' : 'light';
}

/** 화면에 모드를 적용한다. (color-scheme 은 입력 칸·스크롤바 같은 브라우저 기본 부품의 색을 맞춘다) */
function applyTheme(theme: Theme): void {
  const root = document.documentElement;
  root.dataset.theme = theme;
  root.style.colorScheme = theme;
}

/**
 * 현재 모드와 바꾸는 함수를 돌려준다.
 * @returns [현재 모드, 라이트 ↔ 다크 전환 함수]
 */
export function useTheme(): [Theme, () => void] {
  const [theme, setTheme] = useState<Theme>(() => loadTheme() ?? systemTheme());

  useEffect(() => {
    applyTheme(theme);
  }, [theme]);

  // 직접 고른 적이 없으면 운영체제 설정 변경을 따른다.
  useEffect(() => {
    const media = window.matchMedia?.(DARK_QUERY);
    if (!media) {
      return undefined;
    }
    const onChange = () => {
      if (loadTheme() === null) {
        setTheme(systemTheme());
      }
    };
    media.addEventListener('change', onChange);
    return () => media.removeEventListener('change', onChange);
  }, []);

  const toggle = useCallback(() => {
    setTheme((current) => {
      const next: Theme = current === 'dark' ? 'light' : 'dark';
      saveTheme(next);
      return next;
    });
  }, []);

  return [theme, toggle];
}
