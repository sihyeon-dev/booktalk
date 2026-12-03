import { X } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { listWorkRooms } from '../../api/rooms'
import { RoomCard } from '../../chat/RoomCard'
import { BookCover } from '../BookCover'
import { formatDate } from '../bookFormat'
import { AddToShelfButton } from './AddToShelfButton'
import { readStatusLabel } from './shelfFormat'
import '../../styles/shelf.css'

const ROOM_PREVIEW_SIZE = 3

/**
 * 다른 사람 서재의 책 패널(W-14, 읽기 전용): 표지, 읽기 상태·완독, 한줄평, 책 상세 링크,
 * 이 작품의 대화방(카드만, 입장은 로그인), "내 서재에 담기" (prd.md 4.5).
 * 내 서재의 BookPanel(편집용)은 고치지 않고 따로 둔다(BookPanel에는 독서 노트가 붙음).
 */
export function ShelfBookView({ item, mine, onClose }) {
  const { book } = item
  // 책 추가 팝업이 받는 책 모양(검색 결과·책 상세와 같은 칸)으로 맞춘다. 담았는지는 팝업이 409로 알려 준다.
  const [pickable, setPickable] = useState(() => ({
    isbn13: book.isbn13,
    title: book.title,
    authors: book.author ? [book.author] : [],
    translators: [],
    thumbnailUrl: item.coverSource === 'KAKAO' ? item.coverUrl : null,
    selectable: true,
    inMyShelf: false,
  }))

  return (
    <section className="bt-panel shelf-panel" aria-label="책 패널">
      <div className="shelf-panel-head">
        <BookCover isbn13={book.isbn13} title={book.title} thumbnailUrl={item.coverUrl} />
        <div className="shelf-panel-book">
          <h2 className="shelf-panel-title">{book.title}</h2>
          {book.author && <p className="shelf-panel-meta">{book.author}</p>}
          {book.isbn13 ? (
            <Link className="shelf-panel-link" to={`/books/${book.isbn13}`}>
              책 상세 보기
            </Link>
          ) : (
            // 사진으로 등록한 책은 ISBN이 없어 책 상세·대화방과 이어지지 않는다(shelf-3d.md 5.2)
            <p className="shelf-panel-meta">사진으로 등록한 책</p>
          )}
        </div>
        <button type="button" className="bt-iconbtn" aria-label="책 패널 닫기" onClick={onClose}>
          <X className="bt-icon" aria-hidden="true" />
        </button>
      </div>

      <div className="shelf-panel-section">
        <h3 className="bt-label">읽기 상태</h3>
        <p className="shelf-panel-meta">
          {readStatusLabel(item.readStatus)}
          {item.readCount > 0 && ` · ${item.readCount}회 완독 · 최근 ${formatDate(item.lastFinishedDate)}`}
        </p>
      </div>

      <div className="shelf-panel-section">
        <h3 className="bt-label">한줄평</h3>
        <p className={`shelf-review-text${item.oneLineReview ? '' : ' bt-muted'}`}>
          {item.oneLineReview || '아직 한줄평이 없습니다.'}
        </p>
      </div>

      {!mine && book.isbn13 && (
        <div className="shelf-panel-section">
          <AddToShelfButton book={pickable} onShelved={() => setPickable((b) => ({ ...b, inMyShelf: true }))} />
        </div>
      )}

      {book.isbn13 && <WorkRooms workId={book.workId} />}
    </section>
  )
}

/** 이 작품의 진행 중인 대화방 몇 개(④ GET /api/works/{workId}/rooms). 카드를 누르면 입장 흐름은 RoomCard가 맡는다. */
function WorkRooms({ workId }) {
  const [state, setState] = useState({ workId: null, rooms: [] })

  useEffect(() => {
    const controller = new AbortController()
    listWorkRooms(workId, { size: ROOM_PREVIEW_SIZE }, { signal: controller.signal })
      .then((data) => setState({ workId, rooms: data.items }))
      .catch(() => {
        if (!controller.signal.aborted) setState({ workId, rooms: [] })
      })
    return () => controller.abort()
  }, [workId])

  const loaded = state.workId === workId
  return (
    <div className="shelf-panel-section">
      <h3 className="bt-label">이 책의 대화방</h3>
      {!loaded ? (
        <p className="shelf-panel-meta">불러오는 중</p>
      ) : state.rooms.length === 0 ? (
        <p className="shelf-panel-meta">진행 중인 대화방이 없습니다.</p>
      ) : (
        <div className="shelf-view-rooms">
          {state.rooms.map((room) => (
            <RoomCard key={room.roomId} room={room} />
          ))}
        </div>
      )}
    </div>
  )
}
