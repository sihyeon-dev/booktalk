import { useState } from 'react'
import { Outlet } from 'react-router'
import { useAuth } from '../auth/authContext'
import { Header } from '../components/Header'

/**
 * 내 서재 레이아웃: 오른쪽에 로그인 영역 대신 책 패널이 온다(prd.md 5장, architecture.md 5장).
 * 책 패널 내용은 ⑤ 서재에서 화면이 AsideExtra로 채운다.
 * 회원 전용이라 router에서 RequireMember로 감싼다.
 */
export function LibraryLayout() {
  const { authVersion } = useAuth()
  const [asideEl, setAsideEl] = useState(null)

  return (
    <div className="app">
      <Header />
      <div className="app-body">
        <main className="app-main">
          <Outlet key={authVersion} context={{ asideEl }} />
        </main>
        <aside className="app-aside" aria-label="책 패널" ref={setAsideEl} />
      </div>
    </div>
  )
}
