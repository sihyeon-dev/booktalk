/** 공지 날짜 "2026-12-01T13:03:00" → "2026.12.01" (공지 위젯·커뮤니티 공지 탭이 같이 씀) */
export function formatNoticeDate(iso) {
  return iso.slice(0, 10).replaceAll('-', '.')
}
