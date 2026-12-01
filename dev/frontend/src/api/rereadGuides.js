import { api } from './client'

// 재독 가이드 (api-spec.md 6장). 회원 전용, 내 것만. AI(Gemini)는 백엔드만 부르고 프론트는 우리 서버만 부른다.

// AI 답을 기다리므로 기본 15초보다 길게 둔다(서버의 Gemini 읽기 시간 제한 30초보다 길어야 서버 오류를 그대로 받는다).
const GENERATE_TIMEOUT_MS = 60000

/** 저장된 가이드 → { workId, perspectives: [{ title, description }], howToRead, questions, createdAt }. 없으면 404 */
export async function getRereadGuide(workId, { signal } = {}) {
  const { data } = await api.get(`/api/works/${workId}/reread-guide`, { signal })
  return data
}

/** 만들기·다시 만들기(같은 가이드를 덮어씀) → 가이드 */
export async function generateRereadGuide(workId) {
  const { data } = await api.post(`/api/works/${workId}/reread-guide`, null, { timeout: GENERATE_TIMEOUT_MS })
  return data
}
