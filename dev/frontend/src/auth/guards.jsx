import { useEffect } from 'react'
import { Navigate, useLocation } from 'react-router'
import { useToast } from '../components/toastContext'
import { LOGIN_MESSAGES, useAuth } from './authContext'

/**
 * 회원 전용 화면(내 서재, 마이페이지) 가드 (prd.md 3장 로그인 유도 동선 2번).
 * 비회원·만료 토큰으로 들어오면 홈으로 보내고, 홈의 로그인 영역을 강조한다.
 */
export function RequireMember({ children }) {
  const { isMember, sessionEnd, requireLogin } = useAuth()
  const { pathname } = useLocation()
  // 이 화면에서 방금 직접 로그아웃했으면 안내 없이 홈으로만 보낸다.
  const justLoggedOutHere = sessionEnd?.reason === 'logout' && sessionEnd.path === pathname
  const expired = sessionEnd?.reason === 'expired'

  useEffect(() => {
    if (isMember || justLoggedOutHere) return
    requireLogin(expired ? LOGIN_MESSAGES.expired : LOGIN_MESSAGES.memberOnlyPage, '/')
  }, [isMember, justLoggedOutHere, expired, requireLogin])

  if (!isMember) return <Navigate to="/" replace />
  return children
}

/** 회원가입 화면 가드. 로그인·회원가입은 비회원만 하므로(prd.md 3장 표) 회원이면 홈으로 보낸다. */
export function RequireGuest({ children }) {
  const { isMember } = useAuth()
  if (isMember) return <Navigate to="/" replace />
  return children
}

/** 관리자 페이지 가드. 일반 회원이면 홈으로 보내고 "권한이 없습니다"를 알린다. */
export function RequireAdmin({ children }) {
  const { isMember, isAdmin } = useAuth()
  const { showToast } = useToast()
  const blockedMember = isMember && !isAdmin

  useEffect(() => {
    if (blockedMember) showToast('권한이 없습니다.', 'error')
  }, [blockedMember, showToast])

  if (!isMember) return <RequireMember>{children}</RequireMember>
  if (!isAdmin) return <Navigate to="/" replace />
  return children
}
