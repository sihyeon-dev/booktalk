import { useNavigate } from 'react-router'
import { useAuth } from '../auth/authContext'
import { AsideExtra } from '../components/AsideExtra'
import { PagePlaceholder } from '../components/PagePlaceholder'

/** 서재 화면 맨 위 "내 서재 / 서재 탐색" 전환 (prd.md 5장). 내 서재는 회원 전용 동작. */
function ShelfSwitch({ current }) {
  const { isMember, requireLogin } = useAuth()
  const navigate = useNavigate()

  function goMine() {
    if (!isMember) {
      requireLogin('내 서재를 보려면 로그인해 주세요.')
      return
    }
    navigate('/shelf')
  }

  return (
    <div className="bt-switch" role="group" aria-label="서재 범위">
      <button type="button" aria-pressed={current === 'MINE'} onClick={goMine}>
        내 서재
      </button>
      <button type="button" aria-pressed={current === 'EXPLORE'} onClick={() => navigate('/shelves')}>
        서재 탐색
      </button>
    </div>
  )
}

/** 서재 탐색 W-13 (공통 레이아웃, 누구나) */
export function ShelvesPage() {
  return (
    <>
      <div className="page-head">
        <h1 className="bt-h1">서재</h1>
        <ShelfSwitch current="EXPLORE" />
      </div>
      <PagePlaceholder title="서재 탐색" description="공개 서재 목록은 ⑦ 서재 탐색 작업에서 연결합니다." />
    </>
  )
}

/** 내 서재 W-11 (내 서재 레이아웃, 회원 전용) */
export function MyShelfPage() {
  return (
    <>
      <div className="page-head">
        <h1 className="bt-h1">내 서재</h1>
        <ShelfSwitch current="MINE" />
      </div>
      <PagePlaceholder title="내 서재" description="책장과 책 담기는 ⑤ 서재 작업에서 연결합니다." />
      <AsideExtra>
        <section className="bt-panel" aria-label="책 패널">
          <h2 className="bt-panel-title">책 패널</h2>
          <p className="bt-muted" style={{ margin: 0 }}>
            책장에서 책을 누르면 읽기 상태와 한줄평, 독서 노트가 여기에 나옵니다.
          </p>
        </section>
      </AsideExtra>
    </>
  )
}
