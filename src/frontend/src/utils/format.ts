/** 서버 일시(yyyy-MM-dd HH:mm:ss)를 화면용으로 줄인다. 오늘이면 시각, 아니면 날짜. */
export function formatListDate(value: string): string {
  const today = new Date();
  const todayText = [
    today.getFullYear(),
    String(today.getMonth() + 1).padStart(2, '0'),
    String(today.getDate()).padStart(2, '0'),
  ].join('-');
  return value.startsWith(todayText) ? value.slice(11, 16) : value.slice(0, 10);
}

export function formatDateTime(value: string): string {
  return value.slice(0, 16);
}

/** 파일 크기(bytes)를 B/KB/MB 로 표시한다. */
export function formatFileSize(bytes: number): string {
  if (bytes < 1024) {
    return `${bytes} B`;
  }
  if (bytes < 1024 * 1024) {
    return `${(bytes / 1024).toFixed(1)} KB`;
  }
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}
