/** 관리자 표 날짜: 2026.12.01 14:05 */
export function formatDateTime(iso) {
  if (!iso) return ''
  const [date, time] = iso.split('T')
  return `${date.replaceAll('-', '.')} ${time.slice(0, 5)}`
}
