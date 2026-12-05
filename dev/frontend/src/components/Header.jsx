import { Link, useLocation } from 'react-router'
import { useAuth } from '../auth/authContext'

/**
 * 고정 헤더: 로고 + 메뉴 4개(대화방 · 책 · 커뮤니티 · 서재). 좁은 화면에서 부가 영역을 여는 버튼을 표시한다.
 * 서재 메뉴는 회원이면 내 서재, 비회원이면 서재 탐색으로 간다(prd.md 5장: 서재 탐색은 비회원의 기본 화면).
 */
function isShelfPath(pathname) {
  return ['/shelf', '/shelves'].some((path) => pathname === path || pathname.startsWith(`${path}/`))
}

export function Header({ mobileAside, asideLabel }) {
  const { pathname } = useLocation()
  const { isMember } = useAuth()

  const menus = [
    { label: '대화방', to: '/', active: pathname === '/' || pathname.startsWith('/rooms') },
    { label: '책', to: '/books', active: pathname.startsWith('/books') },
    { label: '커뮤니티', to: '/community', active: pathname.startsWith('/community') },
    // /shelf(내 서재)와 /shelves(서재 탐색·다른 사람 서재) 모두 서재 메뉴
    { label: '서재', to: isMember ? '/shelf' : '/shelves', active: isShelfPath(pathname) },
  ]

  return (
    <header className="app-header">
      <div className="bt-header">
        <Link className="bt-logo" to="/">
          <span className="bt-logo-mark" aria-hidden="true">
            <i />
            <i />
            <i />
          </span>
          북톡
        </Link>
        {mobileAside && (
          <button
            ref={mobileAside.toggleRef}
            className="bt-btn app-aside-toggle"
            type="button"
            aria-controls={mobileAside.id}
            aria-expanded={mobileAside.open}
            onClick={() => mobileAside.setOpen(!mobileAside.open)}
          >
            {mobileAside.open ? '본문으로 돌아가기' : asideLabel}
          </button>
        )}
        <nav className="bt-nav" aria-label="주 메뉴">
          {menus.map((menu) => (
            <Link key={menu.label} to={menu.to} aria-current={menu.active ? 'page' : undefined}>
              {menu.label}
            </Link>
          ))}
        </nav>
      </div>
    </header>
  )
}
