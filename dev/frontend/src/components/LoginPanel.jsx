import { CircleAlert } from 'lucide-react'
import { useEffect, useId, useRef, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router'
import { useAuth } from '../auth/authContext'
import { useToast } from './toastContext'
import { isMemberOnlyPath } from '../routes'

/**
 * 오른쪽 영역 맨 위 로그인 영역 (prd.md 3장, 디자인 시스템 LoginPanel).
 * 비회원 / 로그인 안내 강조 / 회원(내 정보) 세 상태. 별도 로그인 페이지는 없고 로그인은 언제나 여기서 한다.
 */
export function LoginPanel() {
  const { isMember } = useAuth()
  return isMember ? <MemberPanel /> : <GuestPanel />
}

function GuestPanel() {
  const { login, loginPrompt, clearLoginPrompt } = useAuth()
  const { pathname } = useLocation()
  // 강조는 안내를 띄운 화면에서만 보인다(다른 메뉴로 옮기면 사라짐).
  const highlight = loginPrompt && loginPrompt.path === pathname ? loginPrompt : null

  // 가입 직후에는 회원가입 화면에서 넘어오며 이 패널이 새로 그려지므로, 첫 값으로 가입한 이메일을 채운다.
  const [email, setEmail] = useState(() => highlight?.email ?? '')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const emailRef = useRef(null)
  const passwordRef = useRef(null)
  const id = useId()
  const errorId = `${id}-error`

  // 안내가 뜰 때마다 포커스를 준다. 이메일이 미리 채워졌으면 비밀번호 칸으로.
  const highlightId = highlight?.id
  const prefilled = Boolean(highlight?.email)
  useEffect(() => {
    if (!highlightId) return
    ;(prefilled ? passwordRef : emailRef).current?.focus()
  }, [highlightId, prefilled])

  async function handleSubmit(event) {
    event.preventDefault()
    if (submitting) return
    if (!email.trim() || !password) {
      setError('이메일과 비밀번호를 입력해 주세요.')
      return
    }
    setSubmitting(true)
    setError('')
    try {
      await login(email.trim(), password)
      // 성공하면 로그인 상태가 바뀌어 이 패널은 내 정보로 바뀌고, 메인 영역은 회원 기준으로 다시 불러온다.
    } catch (e) {
      setError(e.code === 'LOGIN_FAILED' ? '이메일 또는 비밀번호가 맞지 않습니다.' : e.message)
      setSubmitting(false)
    }
  }

  return (
    <form
      className={`bt-panel login-form${highlight ? ' bt-panel-highlight' : ''}`}
      onSubmit={handleSubmit}
      noValidate
      aria-label="로그인"
    >
      {highlight ? (
        <p className="bt-panel-notice" role="status">
          {highlight.message}
        </p>
      ) : (
        <h2 className="bt-panel-title">로그인</h2>
      )}
      <div className="bt-field">
        <label className="bt-label" htmlFor={`${id}-email`}>
          이메일
        </label>
        <input
          ref={emailRef}
          className="bt-input"
          id={`${id}-email`}
          type="email"
          autoComplete="username"
          placeholder="you@example.com"
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          aria-invalid={error ? 'true' : undefined}
          aria-describedby={error ? errorId : undefined}
        />
      </div>
      <div className="bt-field">
        <label className="bt-label" htmlFor={`${id}-password`}>
          비밀번호
        </label>
        <input
          ref={passwordRef}
          className="bt-input"
          id={`${id}-password`}
          type="password"
          autoComplete="current-password"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          aria-invalid={error ? 'true' : undefined}
          aria-describedby={error ? errorId : undefined}
        />
        {error && (
          <p className="bt-help bt-help-error" id={errorId} role="alert" style={{ margin: 0 }}>
            <CircleAlert className="bt-icon" aria-hidden="true" />
            {error}
          </p>
        )}
      </div>
      <button className="bt-btn bt-btn-primary bt-btn-block" type="submit" disabled={submitting}>
        {submitting ? '로그인하는 중' : '로그인'}
      </button>
      <div className="bt-panel-links">
        <Link to="/signup" onClick={clearLoginPrompt}>
          회원가입
        </Link>
      </div>
    </form>
  )
}

function MemberPanel() {
  const { member, isAdmin, logout } = useAuth()
  const { showToast } = useToast()
  const { pathname } = useLocation()
  const navigate = useNavigate()
  const nickname = member?.nickname ?? ''

  function handleLogout() {
    // 회원 전용 화면에서 로그아웃하면 홈으로 옮긴다. 라우터 이동보다 로그아웃이 먼저 반영될 수 있지만,
    // 가드는 로그아웃한 그 화면이면 안내 없이 홈으로만 보낸다(guards.jsx).
    if (isMemberOnlyPath(pathname)) navigate('/', { replace: true })
    logout(pathname)
    showToast('로그아웃했습니다.')
  }

  return (
    <section className="bt-panel" aria-label="내 정보">
      <div className="bt-me">
        <span className="bt-avatar" aria-hidden="true">
          {nickname.slice(0, 1)}
        </span>
        <div>
          <div className="bt-me-name">{nickname}</div>
          {isAdmin && <div className="bt-me-sub">관리자</div>}
        </div>
      </div>
      <div className="login-me-actions">
        <Link className="bt-btn bt-btn-sm" to="/mypage">
          마이페이지
        </Link>
        {isAdmin && (
          <Link className="bt-btn bt-btn-sm" to="/admin">
            관리자 페이지
          </Link>
        )}
        <button className="bt-btn bt-btn-quiet bt-btn-sm" type="button" onClick={handleLogout}>
          로그아웃
        </button>
      </div>
    </section>
  )
}
