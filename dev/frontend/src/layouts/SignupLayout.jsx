import { Outlet } from 'react-router'
import { Header } from '../components/Header'

/** 회원가입 레이아웃: 같은 헤더 + 오른쪽 영역 없이 가운데 폼(400px) (prd.md 5장). */
export function SignupLayout() {
  return (
    <div className="app">
      <Header />
      <main className="app-single">
        <div className="app-single-inner">
          <Outlet />
        </div>
      </main>
    </div>
  )
}
