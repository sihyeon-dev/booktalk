import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { RouterProvider } from 'react-router'
import { router } from './router'
// 순서: 토큰(값) → 디자인 시스템 컴포넌트(bt-) → 북톡 화면 틀 (design-system.md 4장)
import './styles/tokens.css'
import './styles/components.css'
import './styles/layout.css'
import './styles/community.css'

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <RouterProvider router={router} />
  </StrictMode>,
)
