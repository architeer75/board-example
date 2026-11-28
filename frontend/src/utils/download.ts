/**
 * 파일 다운로드 도우미
 *  - 서버가 Content-Disposition 으로 준 파일명(filename*=UTF-8''… 의 한글 포함)을 꺼낸다.
 *  - Blob 을 브라우저 다운로드로 저장한다. (a[download] 클릭)
 */

/** Content-Disposition 에서 파일명을 꺼낸다. RFC 5987 의 filename* 를 우선하고, 없으면 filename 을 쓴다. */
export function fileNameFromDisposition(disposition: string | undefined | null): string | null {
  if (!disposition) {
    return null;
  }
  const extended = /filename\*\s*=\s*([^']*)''([^;]+)/i.exec(disposition);
  if (extended) {
    try {
      return decodeURIComponent(extended[2].trim());
    } catch {
      // 잘못된 인코딩이면 filename 으로 넘어간다.
    }
  }
  const plain = /filename\s*=\s*"?([^";]+)"?/i.exec(disposition);
  return plain ? plain[1].trim() : null;
}

/** Blob 을 파일로 저장한다. */
export function saveBlob(blob: Blob, fileName: string): void {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = fileName;
  document.body.appendChild(a);
  a.click();
  a.remove();
  // 다운로드가 시작된 뒤 메모리를 풀어 준다.
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

/** 오늘 날짜 yyyyMMdd (서버 파일명을 못 읽었을 때 쓰는 기본 파일명용) */
export function todayYmd(): string {
  const d = new Date();
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}${pad(d.getMonth() + 1)}${pad(d.getDate())}`;
}
