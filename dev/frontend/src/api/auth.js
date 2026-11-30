import { api } from './client'

/** 로그인 (api-spec.md 2장) → { accessToken, tokenType, expiresIn, member: { memberId, nickname, role } } */
export async function login({ email, password }) {
  const { data } = await api.post('/api/auth/login', { email, password })
  return data
}

/** 이메일 중복 확인 (api-spec.md 2장) → { available }. 형식이 틀리면 400 INVALID_INPUT(errors의 field는 email). */
export async function checkEmail(email) {
  const { data } = await api.get('/api/auth/check-email', { params: { email } })
  return data
}

/** 닉네임 중복 확인. 한글은 params로 넘겨 axios가 UTF-8로 인코딩하게 한다(api-spec.md 2장). */
export async function checkNickname(nickname) {
  const { data } = await api.get('/api/auth/check-nickname', { params: { nickname } })
  return data
}

/** 회원가입(+서재 생성) → 201 { memberId, email, nickname }. 토큰은 주지 않는다. */
export async function signup({ email, nickname, password, passwordConfirm }) {
  const { data } = await api.post('/api/auth/signup', { email, nickname, password, passwordConfirm })
  return data
}

/** 내 정보 (api-spec.md 2장) → { memberId, nickname, role }. 로그인 응답의 member와 같은 모양. */
export async function fetchMe() {
  const { data } = await api.get('/api/members/me')
  return data
}
