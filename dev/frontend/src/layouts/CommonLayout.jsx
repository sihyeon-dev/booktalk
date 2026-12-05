import { useState } from 'react'
import { Outlet } from 'react-router'
import { useAuth } from '../auth/authContext'
import { Header } from '../components/Header'
import { LoginPanel } from '../components/LoginPanel'
import { useMobileAside } from './useMobileAside'

/**
 * 공통 레이아웃: 헤더 + 왼쪽 메인(여기만 스크롤) + 오른쪽 고정 영역(로그인 영역 → 화면별 부가 정보) (prd.md 5장).
 *
 * 메인 영역에 authVersion을 key로 준다. 로그인·로그아웃·만료로 회원 상태가 바뀌면 메인 화면이 다시 마운트되어
 * 자기 API를 다시 부르고, 회원 기준 값(joined, mine 등)으로 바뀐다(prd.md 3장, api-spec.md 1.2).
 * 오른쪽 로그인 영역은 key 밖에 두어 입력값·포커스가 날아가지 않게 한다.
 */
export function CommonLayout() {
  const { authVersion, isMember, loginPrompt } = useAuth()
  const [asideEl, setAsideEl] = useState(null)
  const mobileAside = useMobileAside(loginPrompt, authVersion)
  const asideLabel = isMember ? '내 정보 · 더보기' : '로그인 · 더보기'

  return (
    <div className="app">
      <Header mobileAside={mobileAside} asideLabel={asideLabel} />
      <div className="app-body" data-mobile-aside-open={mobileAside.open}>
        <main className="app-main">
          <Outlet key={authVersion} context={{ asideEl, setAsideOpen: mobileAside.setOpen }} />
        </main>
        <aside id={mobileAside.id} className="app-aside" tabIndex={-1} aria-label="로그인과 부가 정보">
          <LoginPanel />
          <div className="app-aside-extra" ref={setAsideEl} />
        </aside>
      </div>
    </div>
  )
}
