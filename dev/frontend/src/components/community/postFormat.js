// 커뮤니티 표시 문구. 서버 시각은 한국 시간 "2026-11-26T14:03:00"(오프셋 없음, api-spec.md 1.1)이라
// 글자를 잘라 그대로 보여 준다.

export const CATEGORY_LABELS = { GENERAL: '일반', RECOMMEND: '책추천' }

/** "2026.11.26 14:03" */
export function formatDateTime(value) {
  return `${value.slice(0, 10).replaceAll('-', '.')} ${value.slice(11, 16)}`
}

/** 목록의 작성일: 오늘이면 "14:03", 올해면 "11.26", 그 전이면 "2025.11.26" */
export function formatListDate(value, now = new Date()) {
  const pad = (n) => String(n).padStart(2, '0')
  const today = `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`
  const date = value.slice(0, 10)
  if (date === today) return value.slice(11, 16)
  const dotted = date.replaceAll('-', '.')
  return date.slice(0, 4) === today.slice(0, 4) ? dotted.slice(5) : dotted
}
