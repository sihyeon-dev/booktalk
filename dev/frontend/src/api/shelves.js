import { api, API_BASE_URL } from './client'

/**
 * 직접 올린 표지(coverSource UPLOAD)의 coverUrl은 백엔드 기준 경로(/files/covers/...)라
 * 프론트 주소(5173)에서 그대로 쓰면 깨진다. 서재 책을 받는 모든 함수에서 백엔드 주소를 붙여 돌려준다.
 */
function withCoverUrl(book) {
  if (book?.coverSource === 'UPLOAD' && book.coverUrl?.startsWith('/')) {
    return { ...book, coverUrl: API_BASE_URL + book.coverUrl }
  }
  return book
}

// 내 서재 API (api-spec.md 5.1). 모두 회원 전용이다.

/** 내 서재 정보 → { shelfId, nickname, isPublic, theme, stats, decor: { stage, maxReadCount, nextStage, placedItems: [{ itemId, code, name, slotType, placement }] } } */
export async function fetchMyShelf({ signal } = {}) {
  const { data } = await api.get('/api/shelves/me', { signal })
  return data
}

/** 책장의 책 전부(꽂힌 순서) → 서재 책 배열 */
export async function fetchMyShelfBooks({ signal } = {}) {
  const { data } = await api.get('/api/shelves/me/books', { signal })
  return data.map(withCoverUrl)
}

/** 책 담기 → 서재 책 한 권. coverSource: KAKAO·NONE, readStatus: BEFORE·READING·DONE */
export async function addShelfBook({ isbn13, coverSource, readStatus }) {
  const { data } = await api.post('/api/shelves/me/books', { isbn13, coverSource, readStatus })
  return withCoverUrl(data)
}

/**
 * 사진으로 책 등록(multipart: file, title, author, readStatus) → 서재 책 한 권 (shelf-3d.md 5.2, api-spec.md 5.1).
 * 응답의 book.isbn13은 null(그 회원만 쓰는 책)이고 표지는 올린 사진(UPLOAD)이다.
 */
export async function addPhotoShelfBook({ file, title, author, readStatus }) {
  const form = new FormData()
  form.append('file', file)
  form.append('title', title)
  if (author) form.append('author', author)
  form.append('readStatus', readStatus)
  const { data } = await api.post('/api/shelves/me/books/photo', form, { timeout: 30000 })
  return withCoverUrl(data)
}

/** 읽기 상태·한줄평·표지(KAKAO·NONE) 변경. 바꿀 값만 보낸다(한줄평 ""은 지우기) → 서재 책 한 권 */
export async function updateShelfBook(shelfBookId, changes) {
  const { data } = await api.patch(`/api/shelves/me/books/${shelfBookId}`, changes)
  return withCoverUrl(data)
}

/**
 * 표지 이미지 업로드(multipart, 칸 이름 file) → 서재 책 한 권(coverSource UPLOAD).
 * jpg·png·webp, 2MB 이하. 400 FILE_TOO_LARGE·INVALID_FILE_TYPE (api-spec.md 5.1)
 */
export async function uploadShelfCover(shelfBookId, file) {
  const form = new FormData()
  form.append('file', file)
  // Content-Type은 비워 두면 브라우저가 multipart 경계(boundary)를 넣어 붙인다.
  const { data } = await api.post(`/api/shelves/me/books/${shelfBookId}/cover`, form, { timeout: 30000 })
  return withCoverUrl(data)
}

/** 완독 +1 → { shelfBook, unlocked: { stage, items } } */
export async function finishShelfBook(shelfBookId) {
  const { data } = await api.post(`/api/shelves/me/books/${shelfBookId}/finish`)
  return { ...data, shelfBook: withCoverUrl(data.shelfBook) }
}

/** 순서 저장. 책장의 모든 책 id를 원하는 순서로 보낸다(204). */
export async function saveShelfOrder(shelfBookIds) {
  await api.put('/api/shelves/me/books/order', { shelfBookIds })
}

/** 서재에서 빼기(204). 완독 이력도 지워진다. */
export async function removeShelfBook(shelfBookId) {
  await api.delete(`/api/shelves/me/books/${shelfBookId}`)
}

/** 공개 설정 변경(api-spec.md 5.1 PATCH /api/shelves/me) → 내 서재 정보 */
export async function updateMyShelf({ isPublic }) {
  const { data } = await api.patch('/api/shelves/me', { isPublic })
  return data
}

// 서재 꾸미기 (api-spec.md 5.1). 회원 전용. 그리는 방식은 components/shelf/decorView.js가 정한다.

/**
 * 아이템 전부(잠긴 것 포함, 해금 순서)
 * → [{ itemId, code, name, slotType, minStage, unlockType, unlockValue, unlocked, placement }]
 * placement: 놓은 곳 { surface, x, y, z, rotation }(미터·도, shelf-3d.md 6.2), 보관함에 있거나 잠겼으면 null
 */
export async function fetchMyShelfItems({ signal } = {}) {
  const { data } = await api.get('/api/shelves/me/items', { signal })
  return data
}

/**
 * 아이템 놓기·옮기기 placement = { surface, x, y, z, rotation }, 보관함으로 placement = null → 바뀐 아이템 한 개.
 * 400 ITEM_LOCKED·SLOT_NOT_ALLOWED(면이 맞지 않음·방 밖·45도 단위 아님)
 */
export async function placeShelfItem(itemId, placement) {
  const { data } = await api.put(`/api/shelves/me/items/${itemId}/placement`, placement ?? { surface: null })
  return data
}

// 서재 탐색과 다른 사람의 서재 (api-spec.md 5.2). 모두 누구나 볼 수 있다.

/** 서재 탐색(무한 스크롤) → { items: [{ shelfId, nickname, bookCount, likeCount, spinePreview }], hasNext }. sort: RECENT·LIKES */
export async function fetchShelves({ sort = 'RECENT', page = 0, size = 20 } = {}, { signal } = {}) {
  const { data } = await api.get('/api/shelves', { params: { sort, page, size }, signal })
  return data
}

/** 회원 번호로 그 사람의 서재 찾기 → { shelfId, isPublic }. 비공개여도 막지 않는다. 없는 회원이면 404 */
export async function fetchMemberShelf(memberId, { signal } = {}) {
  const { data } = await api.get(`/api/shelves/by-member/${memberId}`, { signal })
  return data
}

/** 다른 사람(또는 내)의 서재 정보 → 내 서재 정보 + { liked, mine }. 비공개면 403 PRIVATE_SHELF */
export async function fetchShelf(shelfId, { signal } = {}) {
  const { data } = await api.get(`/api/shelves/${shelfId}`, { signal })
  return data
}

/** 그 서재의 책장(읽기 전용, 꽂힌 순서) → 서재 책 배열 */
export async function fetchShelfBooks(shelfId, { signal } = {}) {
  const { data } = await api.get(`/api/shelves/${shelfId}/books`, { signal })
  return data.map(withCoverUrl)
}

// 서재 좋아요·방명록 (api-spec.md 5.2). 방명록 읽기만 누구나, 나머지는 회원.

/** 좋아요(201) → { likeCount, liked: true }. 내 서재는 400 SELF_LIKE, 이미 눌렀으면 409 ALREADY_LIKED */
export async function likeShelf(shelfId) {
  const { data } = await api.post(`/api/shelves/${shelfId}/like`)
  return data
}

/** 좋아요 취소(204). 누르지 않았던 서재도 그대로 성공한다. */
export async function unlikeShelf(shelfId) {
  await api.delete(`/api/shelves/${shelfId}/like`)
}

/**
 * 방명록 한 페이지(최신순, page는 0부터)
 * → { items: [{ guestbookId, writer: { memberId, nickname }, content, createdAt, deletable }], page, size, totalElements, totalPages }
 */
export async function fetchGuestbook(shelfId, { page = 0, size = 10 } = {}, { signal } = {}) {
  const { data } = await api.get(`/api/shelves/${shelfId}/guestbook`, { params: { page, size }, signal })
  return data
}

/** 방명록 작성(300자) → 방명록 한 개 */
export async function createGuestbook(shelfId, content) {
  const { data } = await api.post(`/api/shelves/${shelfId}/guestbook`, { content })
  return data
}

/** 방명록 삭제(204): 작성자·서재 주인·관리자 */
export async function deleteGuestbook(guestbookId) {
  await api.delete(`/api/guestbook/${guestbookId}`)
}

// 독서 통계 (api-spec.md 5.1·5.2). 모든 수는 그 해(한국 시간) 완독 이력 기준이다.

/**
 * 내 서재 통계. year를 빼면 올해
 * → { year, years, finishedCount, bookCount, rereadCount, months: [{ month, count }×12], topAuthors: [{ name, count }] }
 */
export async function fetchMyShelfStats({ year } = {}, { signal } = {}) {
  const { data } = await api.get('/api/shelves/me/stats', { params: year ? { year } : {}, signal })
  return data
}

/** 다른 사람(또는 내) 서재 통계(읽기 전용). 권한은 서재 정보와 같다(비공개는 403 PRIVATE_SHELF). */
export async function fetchShelfStats(shelfId, { year } = {}, { signal } = {}) {
  const { data } = await api.get(`/api/shelves/${shelfId}/stats`, { params: year ? { year } : {}, signal })
  return data
}
