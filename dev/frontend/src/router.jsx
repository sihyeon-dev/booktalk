import { createBrowserRouter } from 'react-router'
import { AppRoot } from './AppRoot'
import { RequireAdmin, RequireGuest, RequireMember } from './auth/guards'
import { CommonLayout } from './layouts/CommonLayout'
import { LibraryLayout } from './layouts/LibraryLayout'
import { SignupLayout } from './layouts/SignupLayout'
import { BookDetailPage } from './pages/BookDetailPage'
import { BooksPage } from './pages/BooksPage'
import { ChatRoomPage } from './pages/ChatRoomPage'
import { CommunityPage } from './pages/CommunityPage'
import { HomePage } from './pages/HomePage'
import { MemberShelfPage } from './pages/MemberShelfPage'
import { MyShelfPage, OtherShelfPage, ShelvesPage } from './pages/ShelfPages'
import { PostDetailPage } from './pages/PostDetailPage'
import { PostWritePage } from './pages/PostWritePage'
import { SignupPage } from './pages/SignupPage'
import { AdminPage, MyPage, NotFoundPage } from './pages/SimplePages'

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
          {
            // 대화방 채팅 화면 W-06: 비회원은 카드(겉)만 보고 들어올 수 없다(prd.md 4.3)
            path: 'rooms/:roomId',
            element: (
              <RequireMember>
                <ChatRoomPage />
              </RequireMember>
            ),
          },
          { path: 'community', element: <CommunityPage /> },
          { path: 'community/:postId', element: <PostDetailPage /> },
          {
            path: 'community/write',
            element: (
              <RequireMember>
                <PostWritePage />
              </RequireMember>
            ),
          },
          {
            path: 'community/:postId/edit',
            element: (
              <RequireMember>
                <PostWritePage />
              </RequireMember>
            ),
          },
          { path: 'shelves', element: <ShelvesPage /> },
          { path: 'shelves/:shelfId', element: <OtherShelfPage /> },
          { path: 'members/:memberId/shelf', element: <MemberShelfPage /> },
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
