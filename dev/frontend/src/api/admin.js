import { api } from './client'

// 관리자 (api-spec.md 9장). 관리자 토큰만 부를 수 있다(일반 회원 403 FORBIDDEN).
// 표는 모두 페이지 번호 방식 → { items, page, size, totalElements, totalPages } (page는 0부터).

const PAGE_SIZE = 20

function params(values) {
  const result = { size: PAGE_SIZE }
  for (const [key, value] of Object.entries(values)) {
    if (value !== undefined && value !== null && value !== '') result[key] = value
  }
  return result
}

/** 신고 목록. status: 'PENDING'(기본)|'RESOLVED'|'REJECTED', targetType: 'ROOM'|'POST'|'COMMENT'|없음(전체) */
export async function listAdminReports({ status, targetType, page = 0 }, { signal } = {}) {
  const { data } = await api.get('/api/admin/reports', { params: params({ status, targetType, page }), signal })
  return data
}

/** 신고 처리: 대상 삭제·폐쇄 + 같은 대상 신고 모두 처리 완료 */
export async function resolveReport(reportId) {
  await api.post(`/api/admin/reports/${reportId}/resolve`)
}

/** 신고 반려: 이 신고 한 건만 */
export async function rejectReport(reportId) {
  await api.post(`/api/admin/reports/${reportId}/reject`)
}

/** 회원 조회 (닉네임·이메일 검색) */
export async function listAdminMembers({ keyword, page = 0 }, { signal } = {}) {
  const { data } = await api.get('/api/admin/members', { params: params({ keyword, page }), signal })
  return data
}

/** 게시글 관리 목록 (삭제된 글 포함) */
export async function listAdminPosts({ keyword, page = 0 }, { signal } = {}) {
  const { data } = await api.get('/api/admin/posts', { params: params({ keyword, page }), signal })
  return data
}

export async function deleteAdminPost(postId) {
  await api.delete(`/api/admin/posts/${postId}`)
}

/** 댓글 관리 목록 (삭제된 댓글 포함) */
export async function listAdminComments({ keyword, page = 0 }, { signal } = {}) {
  const { data } = await api.get('/api/admin/comments', { params: params({ keyword, page }), signal })
  return data
}

export async function deleteAdminComment(commentId) {
  await api.delete(`/api/admin/comments/${commentId}`)
}

/** 대화방 관리 목록. status: 'OPEN'|'ENDED'|'CLOSED'|없음(전체) */
export async function listAdminRooms({ status, keyword, page = 0 }, { signal } = {}) {
  const { data } = await api.get('/api/admin/rooms', { params: params({ status, keyword, page }), signal })
  return data
}

export async function closeAdminRoom(roomId) {
  await api.post(`/api/admin/rooms/${roomId}/close`)
}

// ===== 공지 관리 (목록·상세는 누구나 쓰는 api/notices.js의 listNotices·fetchNotice를 쓴다) =====

/** 공지 작성 { title, content, display: 'HOME'|'COMMUNITY'|'BOTH' } → 공지 상세 */
export async function createNotice(notice) {
  const { data } = await api.post('/api/admin/notices', notice)
  return data
}

/** 공지 수정 (세 칸 모두 보냄) → 공지 상세 */
export async function updateNotice(noticeId, notice) {
  const { data } = await api.patch(`/api/admin/notices/${noticeId}`, notice)
  return data
}

/** 공지 삭제 (실제 삭제, 되돌릴 수 없음) */
export async function deleteNotice(noticeId) {
  await api.delete(`/api/admin/notices/${noticeId}`)
}
