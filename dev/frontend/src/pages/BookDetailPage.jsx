import { ArrowLeft, MessageCirclePlus } from 'lucide-react'
import { useCallback, useEffect, useState } from 'react'
import { Link, useLocation, useNavigate, useParams } from 'react-router'
import { fetchBook } from '../api/books'
import { listWorkRooms } from '../api/rooms'
import { useAuth } from '../auth/authContext'
import { RoomCard } from '../chat/RoomCard'
import { RoomFormModal } from '../chat/RoomFormModal'
import { useSliceList } from '../chat/useSliceList'
import { BookCover } from '../components/BookCover'
import { formatDate, formatPeople, formatPrice, spineColor } from '../components/bookFormat'
import { PagePlaceholder } from '../components/PagePlaceholder'
import { AddToShelfButton } from '../components/shelf/AddToShelfButton'
import { useToast } from '../components/toastContext'

/**
 * 책 상세 W-04 (prd.md 4.2·4.3, api-spec.md 3장). 누구나 볼 수 있고, 대화방 만들기·서재 담기는 회원만.
 * 상세를 열어도 책을 저장하지 않는다(저장은 책을 고른 시점, api-spec.md 1.5).
 * 대화방 만들기는 개설 팝업 W-05, 이 책의 대화방은 GET /api/works/{workId}/rooms(④).
 * 서재 담기는 AddToShelfButton(⑤), 추천글은 ⑦에서 연결한다.
 */
export function BookDetailPage() {
  const { isbn13 } = useParams()
  const location = useLocation()
  const [reloadSeq, setReloadSeq] = useState(0)
  // 응답을 어느 요청(책·다시 시도 횟수)의 것인지와 함께 둔다. 지금 요청과 다르면 "불러오는 중"으로 본다.
  // 그래서 다른 책으로 옮겨 가도 effect 안에서 이전 값을 지울 필요가 없다.
  const requestKey = `${isbn13}#${reloadSeq}`
  const [result, setResult] = useState({ key: null, book: null, error: null })
  const book = result.key === requestKey ? result.book : null
  const error = result.key === requestKey ? result.error : null

  useEffect(() => {
    const controller = new AbortController()
    fetchBook(isbn13, { signal: controller.signal })
      .then((data) => setResult({ key: requestKey, book: data, error: null }))
      .catch((e) => {
        if (!controller.signal.aborted) setResult({ key: requestKey, book: null, error: e })
      })
    return () => controller.abort()
  }, [isbn13, requestKey])

  const retry = useCallback(() => setReloadSeq((n) => n + 1), [])

  /**
   * 서재에 담은 뒤: "내 서재에 있음"으로 바꾸고, 새로 정해진 workId·읽은 회원 수는 화면을 비우지 않고 다시 받는다.
   */
  const markShelved = useCallback(() => {
    const apply = (next) =>
      setResult((prev) => (prev.key === requestKey && prev.book ? { ...prev, book: next(prev.book) } : prev))
    apply((current) => ({ ...current, inMyShelf: true }))
    fetchBook(isbn13)
      .then((data) => apply(() => data))
      .catch(() => {})
  }, [isbn13, requestKey])

  // 검색 결과에서 왔으면 그 검색으로, 아니면 책 메뉴 첫 화면으로 돌아간다.
  const backTo = location.state?.fromSearch ? `/books${location.state.fromSearch}` : '/books'
  const back = (
    <Link className="bt-btn bt-btn-quiet bt-btn-sm book-back" to={backTo}>
      <ArrowLeft className="bt-icon" aria-hidden="true" />
      {location.state?.fromSearch ? '검색 결과로' : '책 검색으로'}
    </Link>
  )

  if (error) {
    // 형식이 틀린 ISBN(400)과 없는 책(404)은 같은 안내. 카카오 실패(502)·연결 실패는 다시 시도할 수 있다.
    const notFound = error.code === 'NOT_FOUND' || error.code === 'INVALID_INPUT'
    return (
      <>
        {back}
        <div className="bt-empty" role="alert">
          <h2 className="bt-empty-title">{notFound ? '책을 찾을 수 없습니다' : '책 정보를 불러오지 못했습니다'}</h2>
          <p className="bt-empty-desc">
            {notFound ? '주소가 잘못되었거나 더 이상 찾을 수 없는 책입니다. 책 검색으로 다시 찾아 주세요.' : error.message}
          </p>
          {notFound ? (
            <Link className="bt-btn" to="/books">
              책 검색으로
            </Link>
          ) : (
            <button type="button" className="bt-btn" onClick={retry}>
              다시 시도
            </button>
          )}
        </div>
      </>
    )
  }

  if (!book) {
    return (
      <>
        {back}
        <div className="bt-status" role="status">
          <span className="bt-dots" aria-hidden="true">
            <i />
            <i />
            <i />
          </span>
          불러오는 중
        </div>
      </>
    )
  }

  return (
    <>
      {back}
      <BookHead book={book} onShelved={markShelved} />
      <section className="book-section" aria-labelledby="book-intro">
        <h2 id="book-intro" className="bt-h2">
          책 소개
        </h2>
        {book.description ? (
          <p className="book-intro">{book.description}</p>
        ) : (
          <p className="book-intro bt-muted">소개 없음</p>
        )}
      </section>
      <section className="book-section" aria-labelledby="book-rooms">
        <h2 id="book-rooms" className="bt-h2">
          이 책의 대화방
        </h2>
        {book.workId == null ? (
          <PagePlaceholder title="아직 대화방이 없습니다" description="첫 대화방을 만들어 이 책 이야기를 시작해 보세요." />
        ) : (
          <WorkRooms workId={book.workId} />
        )}
      </section>
      <section className="book-section" aria-labelledby="book-posts">
        <h2 id="book-posts" className="bt-h2">
          추천글
        </h2>
        {book.workId == null ? (
          <PagePlaceholder title="아직 추천글이 없습니다" description="커뮤니티에서 이 책을 처음으로 추천해 보세요." />
        ) : (
          <PagePlaceholder title="추천글 준비 중" description="이 책의 추천글은 ⑦ 작업에서 연결합니다." />
        )}
      </section>
    </>
  )
}

/** 책 상세 머리: 책등 색 받침 위 큰 표지 + 제목·사람·출판·가격·읽은 회원 수 + 동작 버튼 */
function BookHead({ book, onShelved }) {
  const { isMember, requireLogin } = useAuth()
  const { showToast } = useToast()
  const navigate = useNavigate()
  const [creating, setCreating] = useState(false)
  const people = formatPeople(book.authors, book.translators)
  const pub = [book.publisher, formatDate(book.publishedDate)].filter(Boolean).join(' · ')
  const onSale = book.salePrice != null && book.price != null && book.salePrice < book.price

  // 회원 전용 동작: 비회원이면 그 자리에서 안내하고 로그인 영역을 강조한다(prd.md 3장 1번).
  function createRoom() {
    if (!isMember) {
      requireLogin('대화방을 만들려면 로그인해 주세요.')
      return
    }
    setCreating(true)
  }

  return (
    <header className="book-head">
      <div className={`bt-mat bt-mat-${spineColor(book.isbn13, book.title)} book-head-mat`}>
        <BookCover isbn13={book.isbn13} title={book.title} thumbnailUrl={book.thumbnailUrl} size="lg" />
      </div>
      <div className="book-head-body">
        <h1 className="bt-h1">{book.title}</h1>
        {people && <p className="book-head-people">{people}</p>}
        <dl className="book-facts">
          {pub && (
            <div>
              <dt>출판</dt>
              <dd>{pub}</dd>
            </div>
          )}
          {book.price != null && (
            <div>
              <dt>가격</dt>
              <dd>
                {onSale ? (
                  <>
                    <s className="bt-muted">{formatPrice(book.price)}</s> {formatPrice(book.salePrice)}
                  </>
                ) : (
                  formatPrice(book.price)
                )}
              </dd>
            </div>
          )}
          <div>
            <dt>ISBN</dt>
            <dd>{book.isbn13}</dd>
          </div>
          <div>
            <dt>북톡</dt>
            <dd>{book.readerCount > 0 ? `${book.readerCount}명이 읽음` : '아직 읽은 회원이 없습니다'}</dd>
          </div>
        </dl>
        <div className="bt-row book-head-actions">
          <button type="button" className="bt-btn bt-btn-primary" onClick={createRoom}>
            <MessageCirclePlus className="bt-icon" aria-hidden="true" />
            대화방 만들기
          </button>
          <AddToShelfButton book={book} onShelved={onShelved} />
        </div>
      </div>
      {creating && (
        <RoomFormModal
          book={book}
          onClose={() => setCreating(false)}
          onDone={(room) => navigate(`/rooms/${room.roomId}`)}
        />
      )}
    </header>
  )
}

/** 이 책(작품)의 진행 중인 대화방. 대화가 활발한 방부터 6개씩, "더 보기"로 이어서 (api-spec.md 3장). */
function WorkRooms({ workId }) {
  const fetchPage = useCallback(
    (page, signal) => listWorkRooms(workId, { page, size: 6 }, { signal }),
    [workId],
  )
  const { items, hasNext, loading, error, loadMore, retry } = useSliceList(fetchPage)

  if (items.length === 0 && !loading && !error) {
    return <PagePlaceholder title="진행 중인 대화방이 없습니다" description="첫 대화방을 만들어 이 책 이야기를 시작해 보세요." />
  }
  return (
    <>
      <div className="bt-rooms">
        {items.map((room) => (
          <RoomCard key={room.roomId} room={room} />
        ))}
      </div>
      {loading && (
        <div className="bt-status" role="status">
          <span className="bt-dots" aria-hidden="true">
            <i />
            <i />
            <i />
          </span>
          불러오는 중
        </div>
      )}
      {error && (
        <div className="bt-status" role="alert">
          {error.message}
          <button type="button" className="bt-btn bt-btn-sm" onClick={retry}>
            다시 시도
          </button>
        </div>
      )}
      {!loading && !error && hasNext && (
        <div className="room-more">
          <button type="button" className="bt-btn bt-btn-sm" onClick={loadMore}>
            대화방 더 보기
          </button>
        </div>
      )}
    </>
  )
}
