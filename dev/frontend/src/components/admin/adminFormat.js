/** 관리자 표 날짜: 2026.12.01 14:05 */
export function formatDateTime(iso) {
  if (!iso) return ''
  const [date, time] = iso.split('T')
  return `${date.replaceAll('-', '.')} ${time.slice(0, 5)}`
}

/** 공지 노출 위치 (api-spec.md 8장 display) */
export const DISPLAY_OPTIONS = [
  { value: 'HOME', label: '홈' },
  { value: 'COMMUNITY', label: '커뮤니티' },
  { value: 'BOTH', label: '홈 + 커뮤니티' },
]
