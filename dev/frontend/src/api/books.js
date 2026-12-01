import { api } from './client'

/**
 * 책 검색 (api-spec.md 3장, 무한 스크롤 Slice) → { items, page, size, hasNext }
 * target(title·isbn·publisher·person)·sort(accuracy·latest)는 비우면 서버 기본값(전체·정확도순)을 쓴다.
 * 한글 검색어는 params로 넘겨 axios가 UTF-8로 인코딩하게 한다.
 */
export async function searchBooks({ query, target, sort, page = 0, size = 20 }, { signal } = {}) {
  const params = { query, page, size }
  if (target) params.target = target
  if (sort) params.sort = sort
  const { data } = await api.get('/api/books/search', { params, signal })
  return data
}

/** 책 상세 (api-spec.md 3장). 저장되지 않은 책이면 workId는 null, readerCount는 0. */
export async function fetchBook(isbn13, { signal } = {}) {
  const { data } = await api.get(`/api/books/${encodeURIComponent(isbn13)}`, { signal })
  return data
}

/**
 * "책" 메뉴 첫 화면 목록 (api-spec.md 3장) → [{ workId, isbn13, title, author, thumbnailUrl, count }]
 * most-talked의 count는 최근 24시간 대화 수, most-read는 완독한 회원 수. 비어 있으면 [].
 */
export async function fetchMostTalkedWorks({ size = 10 } = {}, { signal } = {}) {
  const { data } = await api.get('/api/works/most-talked', { params: { size }, signal })
  return data
}

export async function fetchMostReadWorks({ size = 10 } = {}, { signal } = {}) {
  const { data } = await api.get('/api/works/most-read', { params: { size }, signal })
  return data
}
