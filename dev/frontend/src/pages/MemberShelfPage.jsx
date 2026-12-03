import { useEffect, useState } from 'react'
import { Link, Navigate, useParams } from 'react-router'
import { fetchMemberShelf } from '../api/shelves'

/**
 * /members/:memberId/shelf. 닉네임 링크가 닿는 곳으로, 회원 번호로 서재 번호를 찾아 그 서재(/shelves/:id)로 바꿔 보낸다
 * (replace라 뒤로 가기가 이 화면에 걸리지 않는다). 비공개 서재는 서재 화면이 "비공개 서재입니다"를 보여 준다.
 */
export function MemberShelfPage() {
  const { memberId } = useParams()
  const [result, setResult] = useState({ key: null, shelfId: null, failed: false })

  useEffect(() => {
    const controller = new AbortController()
    fetchMemberShelf(memberId, { signal: controller.signal })
      .then((data) => setResult({ key: memberId, shelfId: data.shelfId, failed: false }))
      .catch(() => {
        if (!controller.signal.aborted) setResult({ key: memberId, shelfId: null, failed: true })
      })
    return () => controller.abort()
  }, [memberId])

  if (result.key !== memberId) return <p className="bt-muted" role="status">서재를 찾는 중입니다.</p>
  if (result.shelfId) return <Navigate to={`/shelves/${result.shelfId}`} replace />
  return (
    <div className="bt-empty" role="alert">
      <h2 className="bt-empty-title">서재를 찾을 수 없습니다</h2>
      <p className="bt-empty-desc">없는 회원이거나 불러오지 못했습니다.</p>
      <Link className="bt-btn" to="/shelves">
        서재 탐색으로
      </Link>
    </div>
  )
}
