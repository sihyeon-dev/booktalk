import { Search, X } from 'lucide-react'
import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { leaveRoom, listRooms } from '../api/rooms'
import { useAuth } from '../auth/authContext'
import { PopularRooms } from '../chat/PopularRooms'
import { RoomCard } from '../chat/RoomCard'
import { KEYWORD_MAX } from '../chat/roomRules'
import { useBottomSentinel, useSliceList } from '../chat/useSliceList'
import { AsideExtra } from '../components/AsideExtra'
import { NoticeWidget } from '../components/notice/NoticeWidget'
import { ShelvesWidget } from '../components/shelf/ShelvesWidget'
import { useToast } from '../components/toastContext'

const PAGE_SIZE = 20
const WIDGET_SIZE = 3 // 홈 오른쪽 "내 대화방" 위젯 개수 (api-spec.md 4.1, 제안)
// 범위마다 고를 수 있는 정렬이 다르다. 첫 값이 기본(api-spec.md 4.1).
const SORTS = {
  EXPLORE: [
    { value: 'POPULAR', label: '인기순' },
    { value: 'LATEST', label: '최신순' },
  ],
  MINE: [
    { value: 'RECENT_MESSAGE', label: '최근 메시지순' },
    { value: 'JOINED', label: '입장순' },
  ],
}
const MINE_LOGIN_MESSAGE = '내 대화방을 보려면 로그인해 주세요.'

/**
 * 홈 = 대화방 메뉴 첫 화면 W-01(대화방 탐색)·W-19(내 대화방) (prd.md 4.3, api-spec.md 4.1).
 * 범위·정렬·검색어는 주소(?scope=MINE&sort=&q=)에 둔다. 채팅에서 나와도, 새로고침해도 같은 목록이 열린다.
 * 범위를 바꾸면 정렬은 그 범위의 기본으로 돌아간다(범위와 맞지 않는 정렬은 서버가 400).
 * 비회원이 내 대화방을 고르거나 ?scope=MINE으로 들어오면 API를 부르지 않고 탐색을 보여 주며 로그인 안내를 띄운다.
 */
export function HomePage() {
  const { isMember, requireLogin } = useAuth()
  const [params, setParams] = useSearchParams()
  const wantMine = params.get('scope') === 'MINE'
  const scope = wantMine && isMember ? 'MINE' : 'EXPLORE'
  const sortValues = SORTS[scope].map((s) => s.value)
  const sort = sortValues.includes(params.get('sort')) ? params.get('sort') : sortValues[0]
  const keyword = (params.get('q') ?? '').trim().slice(0, KEYWORD_MAX)

  useEffect(() => {
    if (wantMine && !isMember) requireLogin(MINE_LOGIN_MESSAGE)
  }, [wantMine, isMember, requireLogin])

  function update(next) {
    const s = next.scope ?? scope
    const o = next.scope && next.scope !== scope ? undefined : (next.sort ?? sort)
    const q = next.keyword ?? keyword
    const p = {}
    if (s === 'MINE') p.scope = 'MINE'
    if (o && o !== SORTS[s][0].value) p.sort = o
    if (q) p.q = q
    setParams(p)
  }

  function selectMine() {
    // 회원 전용 동작: 비회원이면 그 자리에서 안내하고 로그인 영역을 강조한다(prd.md 3장 1번).
    if (!isMember) {
      requireLogin(MINE_LOGIN_MESSAGE)
      return
    }
    update({ scope: 'MINE' })
  }

  return (
    <>
      <div className="page-head rooms-home-head">
        <h1 className="bt-h1">대화방</h1>
        <div className="bt-switch" role="group" aria-label="대화방 범위">
          <button type="button" aria-pressed={scope === 'EXPLORE'} onClick={() => update({ scope: 'EXPLORE' })}>
            대화방 탐색
          </button>
          <button type="button" aria-pressed={scope === 'MINE'} onClick={selectMine}>
            내 대화방
          </button>
        </div>
      </div>
      {scope === 'EXPLORE' && !keyword && <PopularRooms key={isMember ? 'member' : 'guest'} />}
      <div className="room-list-head">
        <div className="bt-sort" role="group" aria-label="정렬">
          {SORTS[scope].map((s) => (
            <button key={s.value} type="button" aria-pressed={sort === s.value} onClick={() => update({ sort: s.value })}>
              {s.label}
            </button>
          ))}
        </div>
        {keyword && (
          <span className="bt-tag">
            “{keyword}” 검색 중
            <button type="button" className="bt-tag-remove" aria-label="검색어 지우기" onClick={() => update({ keyword: '' })}>
              <X className="bt-icon" aria-hidden="true" />
            </button>
          </span>
        )}
      </div>
      <RoomList key={`${scope}|${sort}|${keyword}`} scope={scope} sort={sort} keyword={keyword} onExplore={() => update({ scope: 'EXPLORE', keyword: '' })} />
      <AsideExtra>
        <RoomSearchPanel key={keyword} keyword={keyword} scope={scope} onSearch={(q) => update({ keyword: q })} />
        {isMember && <MyRoomsWidget />}
        {isMember && (
          <section className="bt-panel" aria-label="내 서재 바로가기">
            <h2 className="bt-panel-title">내 서재</h2>
            <Link className="bt-btn bt-btn-sm" to="/shelf">
              내 서재로 가기
            </Link>
          </section>
        )}
        {/* 구경해 볼 서재: 공개 서재가 없거나 불러오지 못하면 위젯이 스스로 숨는다(prd.md 4.5 진입 경로 ②) */}
        <ShelvesWidget />
        <NoticeWidget />
      </AsideExtra>
    </>
  )
}

/** 대화방 카드 목록(2열, 무한 스크롤). 내 대화방이면 카드에 입장·나가기 버튼. */
function RoomList({ scope, sort, keyword, onExplore }) {
  const { showToast } = useToast()
  const fetchPage = useCallback(
    (page, signal) => listRooms({ scope, sort, keyword, page, size: PAGE_SIZE }, { signal }),
    [scope, sort, keyword],
  )
  const { items, hasNext, loading, error, loadMore, reload, retry } = useSliceList(fetchPage)
  const sentinelRef = useRef(null)
  useBottomSentinel(sentinelRef, { enabled: hasNext && !loading && !error && items.length > 0, onVisible: loadMore })
  const mine = scope === 'MINE'

  async function leave(room) {
    const owner = room.owner && room.status === 'OPEN'
    const ok = window.confirm(
      owner
        ? `"${room.title}"에서 나가시겠습니까? 방장은 가장 먼저 들어온 참여자에게 넘어갑니다.`
        : `"${room.title}"에서 나가시겠습니까?`,
    )
    if (!ok) return
    try {
      await leaveRoom(room.roomId)
      showToast('대화방에서 나왔습니다.')
      reload()
    } catch (e) {
      showToast(e.message, 'error')
    }
  }

  const firstLoad = items.length === 0
  if (firstLoad && error) {
    return (
      <div className="bt-empty" role="alert">
        <h2 className="bt-empty-title">대화방을 불러오지 못했습니다</h2>
        <p className="bt-empty-desc">{error.message}</p>
        <button type="button" className="bt-btn" onClick={retry}>
          다시 시도
        </button>
      </div>
    )
  }
  if (firstLoad && !loading) {
    return <EmptyRooms mine={mine} keyword={keyword} onExplore={onExplore} />
  }

  return (
    <section aria-label={mine ? '내 대화방' : '대화방 탐색'}>
      <div className="bt-rooms">
        {items.map((room) => (
          <RoomCard
            key={room.roomId}
            room={room}
            actions={
              mine && (
                <>
                  <Link className="bt-btn bt-btn-sm bt-btn-primary" to={`/rooms/${room.roomId}`}>
                    입장
                  </Link>
                  <button type="button" className="bt-btn bt-btn-sm" onClick={() => leave(room)}>
                    나가기
                  </button>
                </>
              )
            }
          />
        ))}
      </div>
      <div ref={sentinelRef} aria-hidden="true" />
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
      {!firstLoad && error && (
        <div className="bt-status" role="alert">
          {error.message}
          <button type="button" className="bt-btn bt-btn-sm" onClick={retry}>
            다시 시도
          </button>
        </div>
      )}
      {!firstLoad && !loading && !error && !hasNext && <div className="bt-status bt-end">대화방을 모두 보았습니다</div>}
    </section>
  )
}

function EmptyRooms({ mine, keyword, onExplore }) {
  let title
  let desc
  let action = null
  if (keyword) {
    title = `“${keyword}”에 맞는 대화방이 없습니다`
    desc = '방 제목, 태그, 책 제목으로 찾습니다. 다른 검색어로 찾아 보세요.'
  } else if (mine) {
    title = '참여 중인 대화방이 없습니다'
    desc = '관심 있는 책의 대화방에 들어가 이야기를 나눠 보세요.'
    action = (
      <button type="button" className="bt-btn" onClick={onExplore}>
        대화방 탐색으로 둘러보기
      </button>
    )
  } else {
    title = '아직 열린 대화방이 없습니다'
    desc = '책을 찾아 첫 대화방을 만들어 보세요.'
    action = (
      <Link className="bt-btn" to="/books">
        책 찾으러 가기
      </Link>
    )
  }
  return (
    <div className="bt-empty">
      <div className="bt-empty-shelf" aria-hidden="true">
        <i style={{ height: 40 }} />
        <i style={{ height: 48 }} />
        <i style={{ height: 34 }} />
      </div>
      <h2 className="bt-empty-title">{title}</h2>
      <p className="bt-empty-desc">{desc}</p>
      {action}
    </div>
  )
}

/** 오른쪽 영역 대화방 검색. 지금 고른 범위 안에서 찾는다(prd.md 4.3). */
function RoomSearchPanel({ keyword, scope, onSearch }) {
  const [text, setText] = useState(keyword)
  return (
    <section className="bt-panel" aria-label="대화방 검색">
      <h2 className="bt-panel-title">대화방 검색</h2>
      <form
        role="search"
        className="bt-input-row"
        onSubmit={(event) => {
          event.preventDefault()
          onSearch(text.trim())
        }}
      >
        <input
          className="bt-input"
          type="search"
          aria-label="대화방 검색어"
          placeholder="방 제목, 태그, 책 제목"
          maxLength={KEYWORD_MAX}
          value={text}
          onChange={(e) => setText(e.target.value)}
        />
        <button type="submit" className="bt-btn bt-btn-sm room-search-btn" aria-label="검색">
          <Search className="bt-icon" aria-hidden="true" />
        </button>
      </form>
      <p className="bt-help">{scope === 'MINE' ? '내 대화방 안에서 찾습니다.' : '진행 중인 대화방에서 찾습니다.'}</p>
    </section>
  )
}

/** 오른쪽 영역 "내 대화방" 위젯: 최근 메시지순 몇 개 + 전체 보기 (prd.md 4.3). */
function MyRoomsWidget() {
  const [result, setResult] = useState({ rooms: null, error: false })

  useEffect(() => {
    const controller = new AbortController()
    listRooms({ scope: 'MINE', size: WIDGET_SIZE }, { signal: controller.signal })
      .then((data) => setResult({ rooms: data.items, error: false }))
      .catch(() => {
        if (!controller.signal.aborted) setResult({ rooms: [], error: true })
      })
    return () => controller.abort()
  }, [])

  return (
    <section className="bt-panel" aria-label="내 대화방 미리보기">
      <h2 className="bt-panel-title">내 대화방</h2>
      {result.rooms == null ? (
        <p className="bt-help">불러오는 중</p>
      ) : result.error ? (
        <p className="bt-help bt-help-error">불러오지 못했습니다.</p>
      ) : result.rooms.length === 0 ? (
        <p className="bt-help">참여 중인 대화방이 없습니다.</p>
      ) : (
        <ul className="my-rooms">
          {result.rooms.map((room) => (
            <li key={room.roomId}>
              <Link to={`/rooms/${room.roomId}`} className={room.status !== 'OPEN' ? 'bt-muted' : undefined}>
                <b>{room.title}</b>
                <span className="bt-muted">{room.lastMessage ? room.lastMessage.content : room.book.title}</span>
              </Link>
            </li>
          ))}
        </ul>
      )}
      <Link className="bt-btn bt-btn-sm" to="/?scope=MINE">
        전체 보기
      </Link>
    </section>
  )
}
