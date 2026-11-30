import { api } from './client'

// 내 서재 API (api-spec.md 5.1). 모두 회원 전용이다.

/** 내 서재 정보 → { shelfId, nickname, isPublic, theme, stats, decor } */
export async function fetchMyShelf({ signal } = {}) {
  const { data } = await api.get('/api/shelves/me', { signal })
  return data
}

/** 책장의 책 전부(꽂힌 순서) → 서재 책 배열 */
export async function fetchMyShelfBooks({ signal } = {}) {
  const { data } = await api.get('/api/shelves/me/books', { signal })
  return data
}

/** 책 담기 → 서재 책 한 권. coverSource: KAKAO·NONE, readStatus: BEFORE·READING·DONE */
export async function addShelfBook({ isbn13, coverSource, readStatus }) {
  const { data } = await api.post('/api/shelves/me/books', { isbn13, coverSource, readStatus })
  return data
}

/** 읽기 상태·한줄평 변경. 바꿀 값만 보낸다(한줄평 ""은 지우기) → 서재 책 한 권 */
export async function updateShelfBook(shelfBookId, changes) {
  const { data } = await api.patch(`/api/shelves/me/books/${shelfBookId}`, changes)
  return data
}

/** 완독 +1 → { shelfBook, unlocked } */
export async function finishShelfBook(shelfBookId) {
  const { data } = await api.post(`/api/shelves/me/books/${shelfBookId}/finish`)
  return data
}

/** 순서 저장. 책장의 모든 책 id를 원하는 순서로 보낸다(204). */
export async function saveShelfOrder(shelfBookIds) {
  await api.put('/api/shelves/me/books/order', { shelfBookIds })
}

/** 서재에서 빼기(204). 완독 이력도 지워진다. */
export async function removeShelfBook(shelfBookId) {
  await api.delete(`/api/shelves/me/books/${shelfBookId}`)
}
