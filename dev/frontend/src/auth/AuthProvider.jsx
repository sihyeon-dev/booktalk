import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import * as authApi from '../api/auth'
import { setUnauthorizedHandler } from '../api/client'
import { clearSession, getToken, loadSession, saveMember, saveSession } from '../api/tokenStorage'
import { AuthContext, LOGIN_MESSAGES } from './authContext'

/**
 * 로그인 상태를 앱 전체에 나눠 준다(architecture.md 5장).
 *
 * - session: { accessToken, member: { memberId, nickname, role }, expiresAt } 또는 null(비회원)
 * - authVersion: 로그인·로그아웃·만료로 회원 ↔ 비회원이 바뀔 때마다 1씩 오른다.
 *   레이아웃이 메인 영역에 key로 주어 현재 화면을 다시 불러온다(prd.md 3장: 로그인 후 화면 이동 없이 회원 기준으로 다시 불러오기).
 * - loginPrompt: { message, path, id, email? } 로그인 영역 강조 요청. path 화면에서만 강조가 보인다.
 *   email은 가입 직후 로그인 칸에 미리 채울 값이다.
 */
export function AuthProvider({ children }) {
  const [session, setSession] = useState(loadSession)
  const [authVersion, setAuthVersion] = useState(0)
  const [loginPrompt, setLoginPrompt] = useState(null)
  // 마지막으로 회원 → 비회원이 된 이유: { reason: 'expired' } | { reason: 'logout', path: 로그아웃한 화면 } | null
  const [sessionEnd, setSessionEnd] = useState(null)
  const promptSeq = useRef(0)

  /**
   * 그 자리에서 로그인 안내 + 로그인 영역 강조. path를 주면 그 화면에서 띄운다(가드·회원가입이 홈으로 보낼 때).
   * options.email을 주면 로그인 칸에 미리 채운다(가입 직후).
   */
  const requireLogin = useCallback((message = LOGIN_MESSAGES.required, path, options) => {
    promptSeq.current += 1
    setLoginPrompt({
      message,
      path: path ?? window.location.pathname,
      id: promptSeq.current,
      email: options?.email,
    })
  }, [])

  const clearLoginPrompt = useCallback(() => setLoginPrompt(null), [])

  /** 토큰이 실제로 있다가 지워질 때만 화면을 다시 불러온다(없던 토큰으로 401이 반복돼도 무한 재요청이 생기지 않게). */
  const expireSession = useCallback(() => {
    if (!getToken()) return
    clearSession()
    setSession(null)
    setSessionEnd({ reason: 'expired' })
    setAuthVersion((v) => v + 1)
    requireLogin(LOGIN_MESSAGES.expired)
  }, [requireLogin])

  const login = useCallback(async (email, password) => {
    const data = await authApi.login({ email, password })
    setSession(saveSession(data))
    setSessionEnd(null)
    setLoginPrompt(null)
    setAuthVersion((v) => v + 1)
  }, [])

  /** @param fromPath 로그아웃을 누른 화면 주소. 라우터가 주소를 먼저 바꿀 수 있어 window.location이 아니라 호출한 쪽이 준다. */
  const logout = useCallback((fromPath = window.location.pathname) => {
    clearSession()
    setSession(null)
    // 가드는 로그아웃한 바로 그 화면에서만 안내 없이 홈으로 보낸다(나중에 직접 들어오면 다시 안내).
    setSessionEnd({ reason: 'logout', path: fromPath })
    setLoginPrompt(null)
    setAuthVersion((v) => v + 1)
  }, [])

  /**
   * 마이페이지에서 닉네임을 바꾼 뒤 저장된 내 정보(헤더·로그인 영역의 닉네임)를 맞춘다.
   * 토큰에는 닉네임이 없어 다시 로그인하지 않아도 되고, 화면을 다시 불러오지도 않는다(authVersion 그대로).
   */
  const updateMember = useCallback((member) => {
    const picked = saveMember(member)
    setSession((s) => (s ? { ...s, member: picked } : s))
  }, [])

  // API 클라이언트가 401 LOGIN_REQUIRED를 받으면 여기로 알린다.
  useEffect(
    () =>
      setUnauthorizedHandler((usedToken) => {
        if (usedToken && usedToken === getToken()) {
          expireSession() // 보낸 토큰이 지금 토큰과 같음 = 만료·위조
        } else if (!usedToken) {
          requireLogin(LOGIN_MESSAGES.required) // 비회원이 회원 API를 부름
        }
        // 이미 지워졌거나 다른 토큰으로 바뀐 뒤 늦게 도착한 401은 무시한다.
      }),
    [expireSession, requireLogin],
  )

  // 새로고침으로 복원한 로그인이면 서버에 내 정보를 물어 토큰이 아직 유효한지 확인하고 닉네임·권한을 맞춘다.
  // 401이면 위 처리기가 만료로 처리한다. 다른 오류(서버 꺼짐 등)는 저장된 정보로 계속 쓴다.
  const restoredToken = useRef(session?.accessToken ?? null)
  useEffect(() => {
    const token = restoredToken.current
    if (!token) return
    let cancelled = false
    authApi
      .fetchMe()
      .then((me) => {
        if (cancelled || getToken() !== token || !me?.memberId) return
        const member = saveMember(me)
        setSession((s) => (s && s.accessToken === token ? { ...s, member } : s))
      })
      .catch(() => {})
    return () => {
      cancelled = true
    }
  }, [])

  // 화면을 열어 둔 채 12시간이 지나면 서버 응답을 기다리지 않고 비회원으로 바꾼다.
  // (누구나 API는 만료 토큰을 비회원으로 처리하므로 401이 오지 않아 화면만 회원으로 남는 것을 막음)
  const expiresAt = session?.expiresAt
  useEffect(() => {
    if (!expiresAt) return
    const timer = setTimeout(expireSession, Math.max(0, expiresAt - Date.now()))
    return () => clearTimeout(timer)
  }, [expiresAt, expireSession])

  const value = useMemo(() => {
    const member = session?.member ?? null
    return {
      member,
      isMember: Boolean(session),
      isAdmin: member?.role === 'ADMIN',
      sessionEnd,
      authVersion,
      loginPrompt,
      login,
      logout,
      requireLogin,
      clearLoginPrompt,
      updateMember,
    }
  }, [session, sessionEnd, authVersion, loginPrompt, login, logout, requireLogin, clearLoginPrompt, updateMember])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
