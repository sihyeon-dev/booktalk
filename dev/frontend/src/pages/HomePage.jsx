import { useState } from 'react'
import { Link } from 'react-router'
import { useAuth } from '../auth/authContext'
import { AsideExtra } from '../components/AsideExtra'
import { PagePlaceholder } from '../components/PagePlaceholder'

/** 홈 = 대화방 메뉴 첫 화면 W-01·W-19. 목록은 ④ 대화방에서 붙인다. */
export function HomePage() {
  const { isMember, requireLogin } = useAuth()
  const [scope, setScope] = useState('ALL')

  function selectMine() {
    // 회원 전용 동작: 비회원이면 그 자리에서 안내하고 로그인 영역을 강조한다(prd.md 3장 1번).
    if (!isMember) {
      requireLogin('내 대화방을 보려면 로그인해 주세요.')
      return
    }
    setScope('MINE')
  }

  return (
    <>
      <div className="page-head">
        <h1 className="bt-h1">대화방</h1>
        <div className="bt-switch" role="group" aria-label="대화방 범위">
          <button type="button" aria-pressed={scope === 'ALL'} onClick={() => setScope('ALL')}>
            대화방 탐색
          </button>
          <button type="button" aria-pressed={scope === 'MINE'} onClick={selectMine}>
            내 대화방
          </button>
        </div>
      </div>
      <PagePlaceholder
        title={scope === 'MINE' ? '내 대화방' : '대화방 탐색'}
        description="대화방 목록은 ④ 대화방 작업에서 연결합니다."
      />
      {isMember && (
        <AsideExtra>
          <section className="bt-panel" aria-label="내 서재 바로가기">
            <h2 className="bt-panel-title">내 서재</h2>
            <Link className="bt-btn bt-btn-sm" to="/shelf">
              내 서재로 가기
            </Link>
          </section>
        </AsideExtra>
      )}
    </>
  )
}
