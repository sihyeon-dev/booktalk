import { Globe, Lock } from 'lucide-react'
import { useState } from 'react'
import { useNavigate } from 'react-router'
import { useAuth } from '../../auth/authContext'
import { useToast } from '../toastContext'

// 내 서재 2D 화면과 3D 화면이 같이 쓰는 머리 부품(전환, 공개 설정, 요약 통계).

/** 서재 화면 맨 위 "내 서재 / 서재 탐색" 전환 (prd.md 5장). 내 서재는 회원 전용 동작. */
export function ShelfSwitch({ current }) {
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

/**
 * 공개 설정(api-spec.md 5.1). 누르면 바로 바뀌고, 공개하면 서재 탐색에 나온다는 것을 알린다.
 * 지금 상태를 버튼 글자로 보여 주고(공개 중·비공개), 누르면 반대로 바뀐다는 것은 aria-label로 알린다.
 */
export function VisibilityToggle({ isPublic, onChange }) {
  const { showToast } = useToast()
  const [busy, setBusy] = useState(false)

  async function toggle() {
    setBusy(true)
    try {
      const shelf = await onChange(!isPublic)
      showToast(
        shelf.isPublic
          ? shelf.stats.bookCount > 0
            ? '서재를 공개했습니다. 서재 탐색에 보입니다.'
            : '서재를 공개했습니다. 책을 1권 이상 담으면 서재 탐색에 보입니다.'
          : '서재를 비공개로 바꿨습니다.',
      )
    } catch (e) {
      showToast(e.message, 'error')
    } finally {
      setBusy(false)
    }
  }

  const Icon = isPublic ? Globe : Lock
  return (
    <button
      type="button"
      className="bt-btn bt-btn-sm"
      aria-pressed={isPublic}
      aria-label={isPublic ? '공개 중, 누르면 비공개로 바꿉니다' : '비공개, 누르면 공개합니다'}
      disabled={busy}
      onClick={toggle}
    >
      <Icon className="bt-icon" aria-hidden="true" />
      {isPublic ? '공개 중' : '비공개'}
    </button>
  )
}

/** 서재 요약 통계(prd.md 4.4) */
export function ShelfStats({ stats }) {
  const items = [
    { label: '담은 책', value: stats.bookCount, unit: '권' },
    { label: '읽은 책', value: stats.readCount, unit: '권' },
    { label: '이번 달 완독', value: stats.finishedThisMonth, unit: '회' },
    { label: '받은 좋아요', value: stats.likeCount, unit: '개' },
  ]
  return (
    <dl className="shelf-stats">
      {items.map((item) => (
        <div key={item.label}>
          <dt>{item.label}</dt>
          <dd>
            <b>{item.value}</b>
            {item.unit}
          </dd>
        </div>
      ))}
    </dl>
  )
}
