import { createBrowserRouter } from 'react-router'
import { AppRoot } from './AppRoot'
import { RequireAdmin, RequireGuest, RequireMember } from './auth/guards'
import { CommonLayout } from './layouts/CommonLayout'
import { LibraryLayout } from './layouts/LibraryLayout'
import { SignupLayout } from './layouts/SignupLayout'
import { BookDetailPage } from './pages/BookDetailPage'
import { BooksPage } from './pages/BooksPage'
import { HomePage } from './pages/HomePage'
import { MyShelfPage, ShelvesPage } from './pages/ShelfPages'
import { SignupPage } from './pages/SignupPage'
import { AdminPage, CommunityPage, MyPage, NotFoundPage } from './pages/SimplePages'

/**
 * 화면 경로. 레이아웃 3종(architecture.md 5장):
 * 공통(헤더 + 메인 + 오른쪽 로그인 영역) / 내 서재(오른쪽에 책 패널) / 회원가입(가운데 폼).
 * 회원 전용 화면은 RequireMember, 관리자 페이지는 RequireAdmin으로 감싼다(prd.md 3장).
 */
export const router = createBrowserRouter([
  {
    element: <AppRoot />,
    children: [
      {
        element: <CommonLayout />,
        children: [
          { index: true, element: <HomePage /> },
          { path: 'books', element: <BooksPage /> },
          { path: 'books/:isbn13', element: <BookDetailPage /> },
          { path: 'community', element: <CommunityPage /> },
          { path: 'shelves', element: <ShelvesPage /> },
          {
            path: 'mypage',
            element: (
              <RequireMember>
                <MyPage />
              </RequireMember>
            ),
          },
          {
            path: 'admin',
            element: (
              <RequireAdmin>
                <AdminPage />
              </RequireAdmin>
            ),
          },
          { path: '*', element: <NotFoundPage /> },
        ],
      },
      {
        element: (
          <RequireMember>
            <LibraryLayout />
          </RequireMember>
        ),
        children: [{ path: 'shelf', element: <MyShelfPage /> }],
      },
      {
        element: <SignupLayout />,
        children: [
          {
            path: 'signup',
            element: (
              <RequireGuest>
                <SignupPage />
              </RequireGuest>
            ),
          },
        ],
      },
    ],
  },
])
