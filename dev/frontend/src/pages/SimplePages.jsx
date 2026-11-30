import { PagePlaceholder } from '../components/PagePlaceholder'

// 뼈대 단계의 화면 자리. 각 화면은 plan.md 해당 묶음에서 자기 파일로 옮겨 채운다.

function SimplePage({ title, description }) {
  return (
    <>
      <div className="page-head">
        <h1 className="bt-h1">{title}</h1>
      </div>
      <PagePlaceholder title="준비 중인 화면입니다" description={description} />
    </>
  )
}

/** 책 메뉴 첫 화면 W-20·검색 W-03 */
export function BooksPage() {
  return <SimplePage title="책" description="책 검색은 ③ 책 작업에서 연결합니다." />
}

/** 커뮤니티 목록 W-08 */
export function CommunityPage() {
  return <SimplePage title="커뮤니티" description="게시판은 ⑥ 커뮤니티 작업에서 연결합니다." />
}

/** 마이페이지 W-17 (회원 전용) */
export function MyPage() {
  return <SimplePage title="마이페이지" description="내 정보 수정과 활동 내역은 후순위 작업에서 연결합니다." />
}

/** 관리자 페이지 W-18 (관리자 전용) */
export function AdminPage() {
  return <SimplePage title="관리자 페이지" description="신고 처리와 회원 조회는 ⑦ 관리자 작업에서 연결합니다." />
}

/** 회원가입 W-02 (단독 레이아웃) */
export function SignupPage() {
  return <SimplePage title="회원가입" description="가입 폼은 ② 회원 작업에서 연결합니다." />
}

export function NotFoundPage() {
  return <SimplePage title="없는 화면입니다" description="주소를 확인하거나 위 메뉴에서 화면을 골라 주세요." />
}
