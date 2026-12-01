import { api } from './client'

// 마이페이지 W-17 (api-spec.md 2장). 모두 회원 전용(토큰 없으면 401 LOGIN_REQUIRED).

/** 마이페이지 내 정보 → { memberId, email, nickname, role, createdAt } */
export async function fetchMyProfile({ signal } = {}) {
  const { data } = await api.get('/api/members/me/profile', { signal })
  return data
}

/** 닉네임 변경 → { memberId, nickname, role } (로그인 응답의 member와 같은 모양). 다른 회원이 쓰면 409 DUPLICATE_NICKNAME */
export async function changeNickname(nickname) {
  const { data } = await api.patch('/api/members/me', { nickname })
  return data
}

/** 비밀번호 변경 → 204. 현재 비밀번호가 틀리면 400 INVALID_INPUT(errors 없이 message만) */
export async function changePassword({ currentPassword, newPassword, newPasswordConfirm }) {
  await api.patch('/api/members/me/password', { currentPassword, newPassword, newPasswordConfirm })
}

/** 내가 쓴 글(페이지 번호, page는 0부터, size 15·30·50) */
export async function listMyPosts({ page = 0, size = 15 } = {}, { signal } = {}) {
  const { data } = await api.get('/api/members/me/posts', { params: { page, size }, signal })
  return data
}

/** 내 댓글(페이지 번호). 각 줄에 글 id·제목이 함께 온다 */
export async function listMyComments({ page = 0, size = 15 } = {}, { signal } = {}) {
  const { data } = await api.get('/api/members/me/comments', { params: { page, size }, signal })
  return data
}
