import { Link, useLocation } from 'react-router'
import { useAuth } from '../auth/authContext'

/**
 * 고정 헤더: 로고 + 메뉴 4개(대화방 · 책 · 커뮤니티 · 서재). 로그인·회원가입 버튼은 두지 않는다(prd.md 5장).
 * 서재 메뉴는 회원이면 내 서재, 비회원이면 서재 탐색으로 간다(prd.md 5장: 서재 탐색은 비회원의 기본 화면).
 */
function isShelfPath(pathname) {
  return ['/shelf', '/shelves'].some((path) => pathname === path || pathname.startsWith(`${path}/`))
}

export function Header() {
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
