import { ArrowLeft, Lock, Plus } from 'lucide-react'
import { Component, lazy, Suspense, useCallback, useEffect, useRef, useState } from 'react'
import { Link, useOutletContext, useParams, useSearchParams } from 'react-router'
import { fetchShelf, fetchShelfBooks, fetchShelves } from '../api/shelves'
import { useBottomSentinel, useSliceList } from '../chat/useSliceList'
import { AsideExtra } from '../components/AsideExtra'
import { Bookcase } from '../components/shelf/Bookcase'
import { BookPanel } from '../components/shelf/BookPanel'
import { CoverEditor } from '../components/shelf/CoverEditor'
import { stageLabel } from '../components/shelf/decorView'
import { Guestbook } from '../components/shelf/Guestbook'
import { ReadingStats } from '../components/shelf/ReadingStats'
import { ShelfDecor } from '../components/shelf/ShelfDecor'
import { ShelfBookView } from '../components/shelf/ShelfBookView'
import { ShelfCard } from '../components/shelf/ShelfCard'
import { ShelfLikeButton } from '../components/shelf/ShelfLikeButton'
import { ShelfStats, ShelfSwitch, VisibilityToggle } from '../components/shelf/ShelfHeaderParts'
import { PhotoBookModal } from '../components/shelf/PhotoBookModal'
import { ShelfRoom } from '../components/shelf/ShelfRoom'
import { StageProgress } from '../components/shelf/StageProgress'
import { UnlockNotice } from '../components/shelf/UnlockNotice'
import { statsKey } from '../components/shelf/shelfFormat'
import { useMyShelf } from '../components/shelf/useMyShelf'
import { ShelfTabs } from '../components/note/ShelfTabs'
import { useShelfItems } from '../components/shelf/useShelfItems'
import { useToast } from '../components/toastContext'
import { why3DUnavailable } from '../components/shelf3d/support'
import '../styles/shelf.css'

// 3D 내 서재는 three.js가 커서 이 화면에서만 따로 불러온다(shelf-3d.md 7장). 다른 화면 첫 로딩은 그대로.
const MyShelf3D = lazy(() => import('../components/shelf3d/MyShelf3D'))
const OtherShelf3D = lazy(() => import('../components/shelf3d/OtherShelf3D'))

const UNAVAILABLE_TEXT = {
  webgl: '이 브라우저는 3D(WebGL)를 쓸 수 없어 2D 서재로 보여 드립니다.',
  reducedMotion: '움직임 줄이기 설정이 켜져 있어 2D 서재로 보여 드립니다.',
  crashed: '3D 화면을 그리지 못해 2D 서재로 보여 드립니다.',
}

/** 3D 화면에서 오류가 나거나 WebGL이 끊기면 2D로 바꾼다 */
class Shelf3DBoundary extends Component {
  constructor(props) {
    super(props)
    this.state = { failed: false }
  }

  static getDerivedStateFromError() {
    return { failed: true }
  }

  componentDidCatch() {
    this.props.onFail()
  }

  render() {
    return this.state.failed ? null : this.props.children
  }
}

const EXPLORE_SORTS = [
  { value: 'RECENT', label: '최근 갱신순' },
  { value: 'LIKES', label: '좋아요순' },
]

/**
 * 서재 탐색 W-13 (공통 레이아웃, 누구나, prd.md 4.5): 공개이면서 책이 1권 이상인 서재 카드, 무한 스크롤.
 * 정렬은 주소(?sort=LIKES)에 둔다. 서재에 들어갔다 돌아와도 같은 정렬로 열린다.
 */
export function ShelvesPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const sort = searchParams.get('sort') === 'LIKES' ? 'LIKES' : 'RECENT'

  return (
    <>
      <div className="page-head">
        <h1 className="bt-h1">서재</h1>
        <div className="shelf-toolbar">
          <ShelfSwitch current="EXPLORE" />
          <div className="bt-sort" role="group" aria-label="정렬">
            {EXPLORE_SORTS.map((s) => (
              <button
                key={s.value}
                type="button"
                aria-pressed={sort === s.value}
                onClick={() => setSearchParams(s.value === 'RECENT' ? {} : { sort: s.value })}
              >
                {s.label}
              </button>
            ))}
          </div>
        </div>
      </div>
      <ShelfList key={sort} sort={sort} />
    </>
  )
}

/** 정렬이 바뀌면 부모가 key를 바꿔 새로 만든다(이전 정렬의 목록·요청이 섞이지 않게). */
function ShelfList({ sort }) {
  const fetchPage = useCallback((page, signal) => fetchShelves({ sort, page }, { signal }), [sort])
  const list = useSliceList(fetchPage)
  const sentinelRef = useRef(null)
  useBottomSentinel(sentinelRef, {
    enabled: list.hasNext && !list.loading && !list.error && list.items.length > 0,
    onVisible: list.loadMore,
  })

  const firstLoad = list.items.length === 0
  return (
    <section aria-label="서재 목록">
      {firstLoad && list.error ? (
        <div className="bt-empty" role="alert">
          <h2 className="bt-empty-title">서재 목록을 불러오지 못했습니다</h2>
          <p className="bt-empty-desc">{list.error.message}</p>
          <button type="button" className="bt-btn" onClick={list.retry}>
            다시 시도
          </button>
        </div>
      ) : firstLoad && !list.loading && !list.hasNext ? (
        <div className="bt-empty">
          <div className="bt-empty-shelf" aria-hidden="true">
            <i style={{ height: 40 }} />
            <i style={{ height: 48 }} />
            <i style={{ height: 34 }} />
          </div>
          <h2 className="bt-empty-title">아직 공개된 서재가 없습니다</h2>
          <p className="bt-empty-desc">내 서재를 공개하면 여기에서 다른 사람들이 구경할 수 있습니다.</p>
        </div>
      ) : (
        <div className="shelf-cards">
          {list.items.map((shelf) => (
            <ShelfCard key={shelf.shelfId} shelf={shelf} />
          ))}
        </div>
      )}
      <div ref={sentinelRef} aria-hidden="true" />
      {list.loading && <LoadingStatus />}
      {!firstLoad && list.error && (
        <div className="bt-status" role="alert">
          {list.error.message}
          <button type="button" className="bt-btn bt-btn-sm" onClick={list.retry}>
            다시 시도
          </button>
        </div>
      )}
      {!firstLoad && !list.loading && !list.error && !list.hasNext && (
        <div className="bt-status bt-end">서재를 모두 보았습니다</div>
      )}
    </section>
  )
}

function LoadingStatus() {
  return (
    <div className="bt-status" role="status">
      <span className="bt-dots" aria-hidden="true">
        <i />
        <i />
        <i />
      </span>
      불러오는 중
    </div>
  )
}

/**
 * 다른 사람의 서재 W-14 (공통 레이아웃, 누구나, prd.md 4.5): 성장 단계·방 그림(놓인 아이템)·통계와 책장을 읽기 전용으로 보여 준다.
 * 책등을 누르면 오른쪽에 읽기 전용 책 패널. 비공개 서재는 주인·관리자가 아니면 "비공개 서재입니다".
 * 아래에는 방명록, 머리에는 좋아요(본인 서재 제외). 좋아요를 누르면 통계의 "받은 좋아요"도 함께 바뀐다.
 */
export function OtherShelfPage() {
  const { setAsideOpen } = useOutletContext()
  const { shelfId } = useParams()
  const [reloadSeq, setReloadSeq] = useState(0)
  const requestKey = `${shelfId}#${reloadSeq}`
  const [result, setResult] = useState({ key: null, shelf: null, books: [], error: null })
  const [selectedId, setSelectedId] = useState(null)
  // 다른 사람 서재도 3D로 보여 준다(읽기 전용). 3D를 못 쓸 때만 아래 2D 화면
  const [unavailable, setUnavailable] = useState(why3DUnavailable)

  useEffect(() => {
    const controller = new AbortController()
    const options = { signal: controller.signal }
    Promise.all([fetchShelf(shelfId, options), fetchShelfBooks(shelfId, options)])
      .then(([shelf, books]) => setResult({ key: requestKey, shelf, books, error: null }))
      .catch((error) => {
        if (!controller.signal.aborted) setResult({ key: requestKey, shelf: null, books: [], error })
      })
    return () => controller.abort()
  }, [shelfId, requestKey])

  const loaded = result.key === requestKey
  const { shelf, books, error } = loaded ? result : { shelf: null, books: [], error: null }
  const selected = books.find((b) => b.shelfBookId === selectedId) ?? null
  const fullRoom = !unavailable && loaded && !error

  // 3D는 내 서재처럼 앱 헤더·오른쪽 영역을 숨기고 화면 전체를 방으로 쓴다
  useEffect(() => {
    if (!fullRoom) return undefined
    document.body.classList.add('shelf3d-mode')
    return () => document.body.classList.remove('shelf3d-mode')
  }, [fullRoom])

  function applyLike({ liked, likeCount }) {
    setResult((r) =>
      r.shelf ? { ...r, shelf: { ...r.shelf, liked, stats: { ...r.shelf.stats, likeCount } } } : r,
    )
  }

  const back = (
    <Link className="bt-btn bt-btn-quiet bt-btn-sm shelf-back" to="/shelves">
      <ArrowLeft className="bt-icon" aria-hidden="true" />
      서재 탐색으로
    </Link>
  )

  if (!loaded) {
    return (
      <>
        {back}
        <LoadingStatus />
      </>
    )
  }

  if (error) {
    const privateShelf = error.code === 'PRIVATE_SHELF'
    const notFound = error.code === 'NOT_FOUND' || error.code === 'INVALID_INPUT'
    return (
      <>
        {back}
        <div className="bt-empty" role="alert">
          {privateShelf && <Lock className="shelf-private-icon" aria-hidden="true" />}
          <h2 className="bt-empty-title">
            {privateShelf ? '비공개 서재입니다' : notFound ? '서재를 찾을 수 없습니다' : '서재를 불러오지 못했습니다'}
          </h2>
          <p className="bt-empty-desc">
            {privateShelf
              ? '주인이 공개하지 않은 서재라 볼 수 없습니다. 다른 서재를 둘러보세요.'
              : notFound
                ? '주소가 잘못되었거나 없는 서재입니다.'
                : error.message}
          </p>
          {privateShelf || notFound ? (
            <Link className="bt-btn" to="/shelves">
              서재 탐색으로
            </Link>
          ) : (
            <button type="button" className="bt-btn" onClick={() => setReloadSeq((n) => n + 1)}>
              다시 시도
            </button>
          )}
        </div>
      </>
    )
  }

  if (fullRoom) {
    return (
      <Shelf3DBoundary onFail={() => setUnavailable('crashed')}>
        <Suspense
          fallback={
            <div className="bt-status s3d-loading" role="status">
              방을 정리하는 중
            </div>
          }
        >
          <OtherShelf3D
            key={shelf.shelfId}
            shelf={shelf}
            books={books}
            onLikeChange={applyLike}
            onContextLost={() => setUnavailable('crashed')}
          />
        </Suspense>
      </Shelf3DBoundary>
    )
  }

  return (
    <>
      {back}
      {unavailable && <p className="shelf-hint">{UNAVAILABLE_TEXT[unavailable]}</p>}
      <div className="page-head">
        <h1 className="bt-h1">{shelf.nickname}의 서재</h1>
        <div className="bt-row">
          <span className="bt-badge bt-badge-cloth">{stageLabel(shelf.decor.stage)}</span>
          {!shelf.isPublic && <span className="bt-badge bt-badge-outline">비공개 서재</span>}
          {shelf.mine ? (
            <Link className="bt-btn bt-btn-sm" to="/shelf">
              내 서재에서 편집하기
            </Link>
          ) : (
            <ShelfLikeButton
              shelfId={shelf.shelfId}
              liked={shelf.liked}
              likeCount={shelf.stats.likeCount}
              onChange={applyLike}
            />
          )}
        </div>
      </div>
      <ShelfStats stats={shelf.stats} />
      <ReadingStats shelfId={shelf.shelfId} />
      <section className="shelf-decor" aria-label="서재 모습">
        <StageProgress decor={shelf.decor} mine={shelf.mine} />
        <ShelfRoom decor={shelf.decor} placedItems={shelf.decor.placedItems} />
      </section>
      {books.length === 0 ? (
        <div className="bt-empty">
          <h2 className="bt-empty-title">아직 꽂힌 책이 없습니다</h2>
        </div>
      ) : (
        <section aria-label="책장">
          <p className="shelf-hint">
            <span className="shelf-hint-desktop">책을 누르면 오른쪽에 책 정보가 나옵니다.</span>
            <span className="shelf-hint-mobile">책을 누르면 책 정보가 나옵니다.</span>
          </p>
          <Bookcase
            books={books}
            selectedId={selectedId}
            onSelect={(id) => {
              setSelectedId(id)
              setAsideOpen(true)
            }}
            onMove={() => {}}
            moveDisabled
          />
        </section>
      )}
      <Guestbook shelfId={shelf.shelfId} />
      {selected && (
        <AsideExtra>
          <ShelfBookView
            key={selected.shelfBookId}
            item={selected}
            mine={shelf.mine}
            onClose={() => {
              setSelectedId(null)
              setAsideOpen(false)
            }}
          />
        </AsideExtra>
      )}
    </>
  )
}

/**
 * 내 서재 W-11 (내 서재 레이아웃, 회원 전용). 오른쪽 영역은 책 패널이다.
 * 통계 아래에 꾸미기(성장 단계·방 그림·보관함), 완독으로 단계가 오르거나 아이템을 얻으면 알림 팝업.
 */
export function MyShelfPage() {
  const { setAsideOpen } = useOutletContext()
  const shelf = useMyShelf()
  const shelfItems = useShelfItems(shelf.decorSeq)
  const { showToast } = useToast()
  const [params] = useSearchParams()
  const [selectedId, setSelectedId] = useState(null)
  const [adding, setAdding] = useState(false)
  // 내 서재는 3D만 보여 준다. 3D를 못 쓰는 이유(WebGL 없음·움직임 줄이기·3D 오류)가 있을 때만 2D 대체 화면
  const [unavailable, setUnavailable] = useState(why3DUnavailable)
  const use3D = !unavailable
  const position = shelf.books.findIndex((b) => b.shelfBookId === selectedId)
  const selected = position < 0 ? null : shelf.books[position]
  const ready = !shelf.loading && !shelf.error

  function selectBook(id) {
    setSelectedId(id)
    setAsideOpen(id != null)
  }

  // 3D는 앱 헤더를 숨기고 화면 전체를 방으로 쓴다. 레이아웃의 오른쪽 책 패널 자리를 접는다
  const fullRoom = use3D && ready
  useEffect(() => {
    if (!fullRoom) return undefined
    document.body.classList.add('shelf3d-mode')
    return () => document.body.classList.remove('shelf3d-mode')
  }, [fullRoom])

  if (fullRoom) {
    return (
      <Shelf3DBoundary onFail={() => setUnavailable('crashed')}>
        <Suspense
          fallback={
            <div className="bt-status s3d-loading" role="status">
              방을 정리하는 중
            </div>
          }
        >
          <MyShelf3D
            shelf={shelf}
            shelfItems={shelfItems}
            initialPanel={params.get('view') === 'notes' ? 'notes' : null}
            onContextLost={() => setUnavailable('crashed')}
          />
        </Suspense>
      </Shelf3DBoundary>
    )
  }

  return (
    <>
      <div className="page-head">
        <h1 className="bt-h1">내 서재</h1>
        <div className="shelf-toolbar">
          <ShelfSwitch current="MINE" />
          {ready && (
            <div className="bt-row">
              <VisibilityToggle isPublic={shelf.shelf.isPublic} onChange={shelf.changeVisibility} />
              <button type="button" className="bt-btn bt-btn-primary" onClick={() => setAdding(true)}>
                <Plus className="bt-icon" aria-hidden="true" />책 등록
              </button>
            </div>
          )}
        </div>
      </div>

      {unavailable && <p className="shelf-hint">{UNAVAILABLE_TEXT[unavailable]}</p>}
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
          <ReadingStats refreshKey={statsKey(shelf.shelf.stats)} />
          <ShelfDecor decor={shelf.shelf.decor} shelfItems={shelfItems} bookCount={shelf.books.length} />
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
              <p className="shelf-hint">
                <span className="shelf-hint-desktop">책을 누르면 오른쪽에 책 패널이 열립니다. 끌어다 놓으면 순서가 바뀝니다.</span>
                <span className="shelf-hint-mobile">책을 누르면 책 패널이 열립니다. 패널에서 책 순서를 바꿀 수 있습니다.</span>
              </p>
              <Bookcase
                books={shelf.books}
                selectedId={selectedId}
                onSelect={selectBook}
                onMove={shelf.reorder}
                moveDisabled={shelf.savingOrder}
              />
            </section>
          )}
        </ShelfTabs>
      )}

      {shelf.unlocked && <UnlockNotice unlocked={shelf.unlocked} onClose={shelf.dismissUnlocked} />}

      {adding && (
        // 서재에서는 표지 사진·스크린샷으로만 책을 등록한다(shelf-3d.md 5.2). 검색으로 담기는 책 상세의 "내 서재에 담기"
        <PhotoBookModal
          onClose={() => setAdding(false)}
          onAdded={(book) => {
            setAdding(false)
            shelf.appendBook(book)
            selectBook(book.shelfBookId)
            showToast('표지를 입혀 서재에 넣었습니다.')
          }}
        />
      )}

      <AsideExtra>
        {selected ? (
          <>
            <BookPanel
              key={selected.shelfBookId}
              item={selected}
              position={position}
              total={shelf.books.length}
              moveDisabled={shelf.savingOrder}
              onClose={() => selectBook(null)}
              onUpdate={shelf.updateBook}
              onFinish={shelf.finishBook}
              onRemove={shelf.removeBook}
              onMove={shelf.reorder}
            />
            <CoverEditor
              key={`cover-${selected.shelfBookId}`}
              item={selected}
              onUpdate={shelf.updateBook}
              onUpload={shelf.uploadCover}
            />
          </>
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
