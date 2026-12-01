import { api } from './client'

// 신고 (api-spec.md 8장). 회원 전용.

/** 신고 접수 { targetType: 'ROOM'|'POST'|'COMMENT', targetId, reason, detail? } → 접수된 신고 한 건 */
export async function createReport(body) {
  const { data } = await api.post('/api/reports', body)
  return data
}
