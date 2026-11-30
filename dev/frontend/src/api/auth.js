import { api } from './client'

/** 로그인 (api-spec.md 2장) → { accessToken, tokenType, expiresIn, member: { memberId, nickname, role } } */
export async function login({ email, password }) {
  const { data } = await api.post('/api/auth/login', { email, password })
  return data
}

/** 내 정보 (api-spec.md 2장). 응답 본문은 ② 회원에서 정하며, 지금은 memberId·nickname·role만 읽는다. */
export async function fetchMe() {
  const { data } = await api.get('/api/members/me')
  return data
}
