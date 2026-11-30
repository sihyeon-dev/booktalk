import { Outlet } from 'react-router'
import { AuthProvider } from './auth/AuthProvider'
import { ToastProvider } from './components/ToastProvider'

// 로그인 상태·토스트는 라우터 안쪽 맨 위에 두어 가드·화면이 Navigate와 함께 쓸 수 있게 한다.
export function AppRoot() {
  return (
    <ToastProvider>
      <AuthProvider>
        <Outlet />
      </AuthProvider>
    </ToastProvider>
  )
}
