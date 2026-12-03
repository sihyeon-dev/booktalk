import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { fetchShelves } from '../../api/shelves'
import { ShelfCard } from './ShelfCard'

const WIDGET_SIZE = 4 // api-spec.md 5.2 "구경해 볼 서재" size=4 (개수 미확정)

/**
 * 홈 오른쪽 "구경해 볼 서재" 위젯 (prd.md 4.5 진입 경로 ②). 최근 갱신순 공개 서재 몇 개와 "더 보기".
 * 홈 오른쪽 영역(HomePage)의 내 서재 바로가기와 공지사항 사이에 둔다(prd.md 5장 오른쪽 영역 순서).
 * 오른쪽 영역은 스크롤되지 않으므로 목록이 비거나 불러오지 못하면 위젯을 통째로 숨긴다.
 */
export function ShelvesWidget() {
  const [shelves, setShelves] = useState(null)

  useEffect(() => {
    const controller = new AbortController()
    fetchShelves({ size: WIDGET_SIZE }, { signal: controller.signal })
      .then((data) => setShelves(data.items))
      .catch(() => {
        if (!controller.signal.aborted) setShelves([])
      })
    return () => controller.abort()
  }, [])

  if (!shelves || shelves.length === 0) return null

  return (
    <section className="bt-panel" aria-labelledby="shelves-widget-title">
      <div className="shelf-widget-head">
        <h2 id="shelves-widget-title" className="bt-panel-title">
          구경해 볼 서재
        </h2>
        <Link className="shelf-panel-link" to="/shelves">
          더 보기
        </Link>
      </div>
      <div className="shelf-widget-list">
        {shelves.map((shelf) => (
          <ShelfCard key={shelf.shelfId} shelf={shelf} compact />
        ))}
      </div>
    </section>
  )
}
