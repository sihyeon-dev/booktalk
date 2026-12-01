import { api } from './client'

// 공지 (api-spec.md 8장). 누구나 본다.

/** 공지 목록 최신순 (페이지 번호) → { items, page, size, totalElements, totalPages }. display: 'HOME' | 'COMMUNITY' */
export async function listNotices({ display, page = 0, size = 15 } = {}, { signal } = {}) {
  const params = { page, size }
  if (display) params.display = display
  const { data } = await api.get('/api/notices', { params, signal })
  return data
}

/** 공지 상세 → { noticeId, title, content, display, createdAt, updatedAt } */
export async function fetchNotice(noticeId, { signal } = {}) {
  const { data } = await api.get(`/api/notices/${noticeId}`, { signal })
  return data
}
