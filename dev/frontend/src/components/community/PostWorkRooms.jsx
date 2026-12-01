import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { listWorkRooms } from '../../api/rooms'
import { RoomCard } from '../../chat/RoomCard'

// 오른쪽 영역은 스크롤하지 않으므로(prd.md 5장) 한 화면에 들어가는 만큼만 보여 준다.
const PREVIEW_SIZE = 3

/**
 * 글 상세 오른쪽 영역의 "이 책의 대화방" (api-spec.md 3장·7장).
 * 진행 중인 방을 인기순으로 몇 개 보여 주고, 나머지는 책 상세(W-04)의 전체 목록으로 보낸다.
 * 카드를 누르면 입장 흐름(비회원 로그인 안내 포함)은 RoomCard가 맡는다.
 * 작품이 없으면(workId 없음, 404) 방이 없는 것과 같게 보여 준다.
 */
export function PostWorkRooms({ book }) {
  const { workId, isbn13 } = book
  const [reloadSeq, setReloadSeq] = useState(0)
  // key가 지금 workId·재시도 번호와 다르면 아직 불러오는 중이다.
  const [result, setResult] = useState({ key: null, rooms: [], hasNext: false, error: null })
  const key = `${workId}:${reloadSeq}`

  useEffect(() => {
    if (workId == null) return undefined
    const controller = new AbortController()
    const requestKey = `${workId}:${reloadSeq}`
    listWorkRooms(workId, { size: PREVIEW_SIZE }, { signal: controller.signal })
      .then((data) => setResult({ key: requestKey, rooms: data.items, hasNext: data.hasNext, error: null }))
      .catch((e) => {
        if (controller.signal.aborted) return
        // 작품이 지워졌거나 없는 경우: 오류 대신 "진행 중인 대화방 없음"으로 보여 준다.
        if (e.code === 'NOT_FOUND') setResult({ key: requestKey, rooms: [], hasNext: false, error: null })
        else setResult({ key: requestKey, rooms: [], hasNext: false, error: e })
      })
    return () => controller.abort()
  }, [workId, reloadSeq])

  const bookPath = `/books/${isbn13}`
  let content
  if (workId == null) {
    content = <p className="aside-text">진행 중인 대화방이 없습니다.</p>
  } else if (result.key !== key) {
    content = (
      <p className="aside-text" role="status">
        불러오는 중
      </p>
    )
  } else if (result.error) {
    content = (
      <div className="post-rooms-error" role="alert">
        <p className="aside-text">{result.error.message}</p>
        <button type="button" className="bt-btn bt-btn-sm" onClick={() => setReloadSeq((n) => n + 1)}>
          다시 시도
        </button>
      </div>
    )
  } else if (result.rooms.length === 0) {
    content = <p className="aside-text">진행 중인 대화방이 없습니다. 책 상세에서 첫 대화방을 만들어 보세요.</p>
  } else {
    content = (
      <div className="post-rooms">
        {result.rooms.map((room) => (
          <RoomCard key={room.roomId} room={room} />
        ))}
      </div>
    )
  }

  return (
    <section className="bt-panel" aria-label="이 책의 대화방">
      <h2 className="bt-panel-title">이 책의 대화방</h2>
      {content}
      <Link className="bt-btn bt-btn-sm" to={bookPath}>
        {result.key === key && result.hasNext ? '대화방 더 보기' : '책 상세 보기'}
      </Link>
    </section>
  )
}
