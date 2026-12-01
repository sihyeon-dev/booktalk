import { Plus } from 'lucide-react'
import { useState } from 'react'
import { useNavigate } from 'react-router'
import { useAuth } from '../auth/authContext'
import { AsideExtra } from '../components/AsideExtra'
import { PagePlaceholder } from '../components/PagePlaceholder'
import { AddBookModal } from '../components/shelf/AddBookModal'
import { Bookcase } from '../components/shelf/Bookcase'
import { BookPanel } from '../components/shelf/BookPanel'
import { useMyShelf } from '../components/shelf/useMyShelf'
import { ShelfTabs } from '../components/note/ShelfTabs'
import { useToast } from '../components/toastContext'
import '../styles/shelf.css'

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

/** 내 서재 W-11 (내 서재 레이아웃, 회원 전용). 오른쪽 영역은 책 패널이다. */
export function MyShelfPage() {
  const shelf = useMyShelf()
  const { showToast } = useToast()
  const [selectedId, setSelectedId] = useState(null)
  const [adding, setAdding] = useState(false)
  const position = shelf.books.findIndex((b) => b.shelfBookId === selectedId)
  const selected = position < 0 ? null : shelf.books[position]
  const ready = !shelf.loading && !shelf.error

  return (
    <>
      <div className="page-head">
        <h1 className="bt-h1">내 서재</h1>
        <div className="shelf-toolbar">
          <ShelfSwitch current="MINE" />
          {ready && (
            <div className="bt-row">
              {/* 공개 설정을 바꾸는 기능은 ⑦에서 붙인다. 지금은 상태만 보여 준다. */}
              <span className="bt-badge bt-badge-outline">
                {shelf.shelf.isPublic ? '공개 서재' : '비공개 서재'}
              </span>
              <button type="button" className="bt-btn bt-btn-primary" onClick={() => setAdding(true)}>
                <Plus className="bt-icon" aria-hidden="true" />책 추가
              </button>
            </div>
          )}
        </div>
      </div>

      {shelf.loading ? (
        <div className="bt-status" role="status">
          <span className="bt-dots" aria-hidden="true">
            <i />
            <i />
            <i />
          </span>
          불러오는 중
        </div>
      ) : shelf.error ? (
        <div className="bt-empty" role="alert">
          <h2 className="bt-empty-title">서재를 불러오지 못했습니다</h2>
          <p className="bt-empty-desc">{shelf.error.message}</p>
          <button type="button" className="bt-btn" onClick={shelf.retry}>
            다시 시도
          </button>
        </div>
      ) : (
        <ShelfTabs>
          <ShelfStats stats={shelf.shelf.stats} />
          {shelf.books.length === 0 ? (
            <div className="bt-empty">
              <div className="bt-empty-shelf" aria-hidden="true">
                <i style={{ height: 40 }} />
                <i style={{ height: 48 }} />
                <i style={{ height: 34 }} />
              </div>
              <h2 className="bt-empty-title">책장이 비어 있습니다</h2>
              <p className="bt-empty-desc">읽은 책, 읽고 있는 책, 읽고 싶은 책을 꽂아 나만의 서재를 만들어 보세요.</p>
              <button type="button" className="bt-btn" onClick={() => setAdding(true)}>
                첫 책 담기
              </button>
            </div>
          ) : (
            <section aria-label="책장">
              <p className="shelf-hint">책을 누르면 오른쪽에 책 패널이 열립니다. 끌어다 놓으면 순서가 바뀝니다.</p>
              <Bookcase
                books={shelf.books}
                selectedId={selectedId}
                onSelect={setSelectedId}
                onMove={shelf.reorder}
                moveDisabled={shelf.savingOrder}
              />
            </section>
          )}
        </ShelfTabs>
      )}

      {adding && (
        <AddBookModal
          onClose={() => setAdding(false)}
          onAdded={(book) => {
            setAdding(false)
            shelf.appendBook(book)
            setSelectedId(book.shelfBookId)
            showToast('내 서재에 담았습니다.')
          }}
          onAlreadyAdded={shelf.refresh}
        />
      )}

      <AsideExtra>
        {selected ? (
          <BookPanel
            key={selected.shelfBookId}
            item={selected}
            position={position}
            total={shelf.books.length}
            moveDisabled={shelf.savingOrder}
            onClose={() => setSelectedId(null)}
            onUpdate={shelf.updateBook}
            onFinish={shelf.finishBook}
            onRemove={shelf.removeBook}
            onMove={shelf.reorder}
          />
        ) : (
          <section className="bt-panel" aria-label="책 패널">
            <h2 className="bt-panel-title">책 패널</h2>
            <p className="bt-muted" style={{ margin: 0 }}>
              책장에서 책을 누르면 읽기 상태와 한줄평이 여기에 나옵니다.
            </p>
          </section>
        )}
      </AsideExtra>
    </>
  )
}

/** 서재 요약 통계(prd.md 4.4) */
function ShelfStats({ stats }) {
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
