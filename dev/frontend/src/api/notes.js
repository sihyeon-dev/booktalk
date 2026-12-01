import { api } from './client'

// 독서 노트 (api-spec.md 6장). 모두 회원 전용이고 내 노트만 다룬다.

/** 내 노트 최신순 (무한 스크롤 Slice) → { items, page, size, hasNext }. workId를 주면 그 책만. */
export async function listNotes({ workId, page = 0, size = 20 } = {}, { signal } = {}) {
  const params = { page, size }
  if (workId) params.workId = workId
  const { data } = await api.get('/api/notes', { params, signal })
  return data
}

/** 작성 { workId, page, quote, thought, sourceRoomId? } → 노트 한 건 */
export async function createNote(body) {
  const { data } = await api.post('/api/notes', body)
  return data
}

/** 수정. 세 칸(page, quote, thought)을 모두 보낸다 → 노트 한 건 */
export async function updateNote(noteId, body) {
  const { data } = await api.patch(`/api/notes/${noteId}`, body)
  return data
}

export async function deleteNote(noteId) {
  await api.delete(`/api/notes/${noteId}`)
}
