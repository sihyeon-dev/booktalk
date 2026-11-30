import { createContext, useContext } from 'react'

export const AuthContext = createContext(null)

/** 로그인 상태. AuthProvider 안에서만 쓴다. */
export function useAuth() {
  const value = useContext(AuthContext)
  if (!value) throw new Error('useAuth는 AuthProvider 안에서만 쓸 수 있습니다.')
  return value
}

// 로그인 안내 문구 (prd.md 3장, 디자인 시스템 LoginPanel: 동작을 이름으로 말함)
export const LOGIN_MESSAGES = {
  required: '로그인이 필요합니다. 로그인해 주세요.',
  expired: '로그인이 만료되었습니다. 다시 로그인해 주세요.',
  memberOnlyPage: '로그인이 필요한 화면입니다. 로그인해 주세요.',
  signupDone: '가입이 완료되었습니다. 로그인해 주세요.',
  signin: '이메일과 비밀번호로 로그인해 주세요.',
}
