import { api } from './client'

// 대화방 REST (api-spec.md 4.1, 3장 작품별 대화방). 응답 모양은 명세 그대로 돌려준다.

/**
 * 홈 대화방 목록 (무한 스크롤 Slice) → { items, page, size, hasNext }
 * scope: EXPLORE(누구나) | MINE(회원). sort를 비우면 범위의 기본 정렬(POPULAR / RECENT_MESSAGE).
 */
export async function listRooms({ scope = 'EXPLORE', sort, keyword, page = 0, size = 20 }, { signal } = {}) {
  const params = { scope, page, size }
  if (sort) params.sort = sort
  if (keyword) params.keyword = keyword
  const { data } = await api.get('/api/rooms', { params, signal })
  return data
}

/** 책 상세의 이 작품 대화방 (진행 중인 방, 인기순) */
export async function listWorkRooms(workId, { page = 0, size = 20 } = {}, { signal } = {}) {
  const { data } = await api.get(`/api/works/${workId}/rooms`, { params: { page, size }, signal })
  return data
}

export async function fetchRoom(roomId, { signal } = {}) {
  const { data } = await api.get(`/api/rooms/${roomId}`, { signal })
  return data
}

/** 개설 { isbn13, title, tags, maxMembers } → 대화방 카드(joined·owner true) */
export async function createRoom(body) {
  const { data } = await api.post('/api/rooms', body)
  return data
}

/** 입장. 이미 참여 중이면 그대로 카드. ROOM_FULL·ROOM_CLOSED·NOT_FOUND 오류가 날 수 있다. */
export async function joinRoom(roomId) {
  const { data } = await api.post(`/api/rooms/${roomId}/join`)
  return data
}

export async function leaveRoom(roomId) {
  await api.post(`/api/rooms/${roomId}/leave`)
}

/** 메시지 이어 불러오기 (커서) → { items(오래된 순), hasNext }. before를 비우면 가장 최근부터. */
export async function fetchMessages(roomId, { before, size = 30 } = {}, { signal } = {}) {
  const params = { size }
  if (before) params.before = before
  const { data } = await api.get(`/api/rooms/${roomId}/messages`, { params, signal })
  return data
}

/** 참여자 목록 [{ memberId, nickname, owner, joinedAt }] (방장 먼저) */
export async function fetchParticipants(roomId, { signal } = {}) {
  const { data } = await api.get(`/api/rooms/${roomId}/participants`, { signal })
  return data
}

/** 방 설정 변경(방장). 바꿀 값만 보낸다. tags를 보내면 통째로 바뀐다. → 바뀐 카드 */
export async function updateRoom(roomId, body) {
  const { data } = await api.patch(`/api/rooms/${roomId}`, body)
  return data
}

export async function endRoom(roomId) {
  await api.post(`/api/rooms/${roomId}/end`)
}
