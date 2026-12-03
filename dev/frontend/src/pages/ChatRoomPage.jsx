import { ArrowLeft, Crown, LogOut, Settings, Users } from 'lucide-react'
import { useCallback, useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { endRoom, fetchMessages, fetchParticipants, fetchRoom, joinRoom, leaveRoom } from '../api/rooms'
import { LOGIN_MESSAGES, useAuth } from '../auth/authContext'
import { RoomFormModal } from '../chat/RoomFormModal'
import { formatDay, formatTime, isComposingEnter, MESSAGE_MAX } from '../chat/roomRules'
import { useRoomSocket } from '../chat/useRoomSocket'
import { AsideExtra } from '../components/AsideExtra'
import { BookCover } from '../components/BookCover'
import { QuickMemo } from '../components/note/QuickMemo'
import { ReportButton } from '../components/report/ReportButton'
import { spineColor } from '../components/bookFormat'
import { useToast } from '../components/toastContext'
import { MemberLink } from '../components/MemberLink'

const PAGE_SIZE = 30
const NEAR_BOTTOM_PX = 120
// 참여자 수가 바뀌는 사건 / 방 정보가 바뀌는 사건 (api-spec.md 4.2 event)
const PARTICIPANT_EVENTS = ['JOIN', 'LEAVE', 'OWNER_CHANGED']
const ROOM_EVENTS = ['ROOM_UPDATED', 'ROOM_ENDED', 'ROOM_CLOSED', 'OWNER_CHANGED', 'JOIN', 'LEAVE']

/** 입장 실패를 화면 문구로 (wireframe.md W-06: 정원 초과, 폐쇄) */
function joinErrorView(error) {
  switch (error.code) {
    case 'ROOM_FULL':
      return { title: '정원이 가득 찬 대화방입니다', desc: '자리가 나면 다시 들어와 주세요. 다른 대화방을 둘러볼 수도 있습니다.' }
    case 'ROOM_CLOSED':
      return { title: '종료된 대화방입니다', desc: '종료된 대화방에는 새로 들어갈 수 없습니다.' }
    case 'NOT_FOUND':
    case 'INVALID_INPUT':
      return { title: '대화방을 찾을 수 없습니다', desc: '주소가 잘못되었거나 없어진 대화방입니다.' }
    default:
      return { title: '대화방에 들어가지 못했습니다', desc: error.message, retry: true }
  }
}

/**
 * 대화방 채팅 화면 W-06 (prd.md 4.3, api-spec.md 4.1·4.2). 회원 전용(라우터 가드).
 *
 * 들어오면 ① 입장(REST, 이미 참여 중이면 그대로) ② STOMP 연결·구독 ③ 최근 메시지 불러오기 순서로 연다.
 * 구독을 메시지 불러오기보다 먼저 해야 그사이 메시지를 놓치지 않는다. 두 쪽에서 같은 메시지가 오므로 messageId로 합친다.
 * 내 메시지도 구독으로 돌아온 것만 그린다(서버에 저장된 것만 보이게).
 * 화면을 떠나도 참여자로 남는다("나가기"를 눌러야 나감, prd.md 4.3). 연결만 끊는다.
 */
export function ChatRoomPage() {
  const { roomId } = useParams()
  // 다른 방으로 옮기면 상태를 모두 새로 시작한다.
  return <ChatRoom key={roomId} roomId={Number(roomId)} />
}

function ChatRoom({ roomId }) {
  const { member, requireLogin } = useAuth()
  const { showToast } = useToast()
  const navigate = useNavigate()

  const [joinSeq, setJoinSeq] = useState(0)
  const [joined, setJoined] = useState({ seq: -1, room: null, error: null })
  const [room, setRoom] = useState(null)
  const [participants, setParticipants] = useState([])
  const [messages, setMessages] = useState(() => new Map())
  const [hasOlder, setHasOlder] = useState(false)
  const [loadingOlder, setLoadingOlder] = useState(false)
  const [loaded, setLoaded] = useState(false) // 첫 메시지 목록을 받았는지(빈 방 안내용)
  const [fatal, setFatal] = useState(null)
  const [modal, setModal] = useState(null) // 'settings'
  const scrollerRef = useRef(null)
  const pendingScroll = useRef(null) // { type: 'bottom' } | { type: 'keep', height, top }
  const firstLoadDone = useRef(false)

  const joinError = joined.seq === joinSeq ? joined.error : null
  const ready = joined.seq === joinSeq && joined.room != null

  // ① 입장. 성공하면 카드로 방 정보를 채운다.
  useEffect(() => {
    let cancelled = false
    joinRoom(roomId)
      .then((card) => {
        if (cancelled) return
        setRoom(card)
        setJoined({ seq: joinSeq, room: card, error: null })
      })
      .catch((e) => {
        if (!cancelled) setJoined({ seq: joinSeq, room: null, error: e })
      })
    return () => {
      cancelled = true
    }
  }, [roomId, joinSeq])

  const mergeMessages = useCallback((list) => {
    setMessages((prev) => {
      const next = new Map(prev)
      for (const m of list) next.set(m.messageId, m)
      return next
    })
  }, [])

  const reloadParticipants = useCallback(() => {
    fetchParticipants(roomId)
      .then(setParticipants)
      .catch(() => {})
  }, [roomId])

  const reloadRoom = useCallback(() => {
    fetchRoom(roomId)
      .then(setRoom)
      .catch(() => {})
  }, [roomId])

  const isNearBottom = () => {
    const el = scrollerRef.current
    return !el || el.scrollHeight - el.scrollTop - el.clientHeight < NEAR_BOTTOM_PX
  }

  // ③ 연결(재연결 포함)될 때마다 최근 메시지를 다시 불러와 끊긴 사이를 채운다.
  const onConnected = useCallback(() => {
    fetchMessages(roomId, { size: PAGE_SIZE })
      .then((data) => {
        if (!firstLoadDone.current) {
          firstLoadDone.current = true
          setLoaded(true)
          setHasOlder(data.hasNext)
          pendingScroll.current = { type: 'bottom' }
        } else if (isNearBottom()) {
          pendingScroll.current = { type: 'bottom' }
        }
        mergeMessages(data.items)
      })
      .catch((e) => showToast(e.message, 'error'))
    reloadParticipants()
    reloadRoom()
  }, [roomId, mergeMessages, reloadParticipants, reloadRoom, showToast])

  const onMessage = useCallback(
    (payload) => {
      const { event, ...message } = payload
      // 보고 있던 곳이 맨 아래거나 내가 보낸 메시지면 맨 아래로 따라간다.
      if (isNearBottom() || message.sender?.memberId === member?.memberId) {
        pendingScroll.current = { type: 'bottom' }
      }
      mergeMessages([message])
      if (PARTICIPANT_EVENTS.includes(event)) reloadParticipants()
      if (ROOM_EVENTS.includes(event)) reloadRoom()
    },
    [member?.memberId, mergeMessages, reloadParticipants, reloadRoom],
  )

  const onFatal = useCallback(
    (code) => {
      setFatal(code)
      if (code === 'LOGIN_REQUIRED') requireLogin(LOGIN_MESSAGES.expired)
    },
    [requireLogin],
  )

  // ② STOMP. 입장에 성공한 뒤에만 연결한다(참여자가 아니면 구독이 거부되므로).
  const { status, send } = useRoomSocket(roomId, {
    enabled: ready,
    onConnected,
    onMessage,
    onSendError: (error) => showToast(error.message, 'error'),
    onFatal,
  })

  const sorted = useMemo(() => [...messages.values()].sort((a, b) => a.messageId - b.messageId), [messages])

  // 메시지 목록이 바뀐 뒤 스크롤 위치를 맞춘다(그리기 전에 해야 깜빡이지 않음).
  useLayoutEffect(() => {
    const el = scrollerRef.current
    const pending = pendingScroll.current
    if (!el || !pending) return
    pendingScroll.current = null
    if (pending.type === 'bottom') {
      el.scrollTop = el.scrollHeight
    } else {
      // 위에 이전 메시지를 붙였으면 늘어난 높이만큼 내려 보던 곳을 그대로 둔다.
      el.scrollTop = pending.top + (el.scrollHeight - pending.height)
    }
  }, [sorted])

  async function loadOlder() {
    const oldest = sorted[0]
    if (!oldest || loadingOlder) return
    setLoadingOlder(true)
    try {
      const data = await fetchMessages(roomId, { before: oldest.messageId, size: PAGE_SIZE })
      const el = scrollerRef.current
      if (el) pendingScroll.current = { type: 'keep', height: el.scrollHeight, top: el.scrollTop }
      mergeMessages(data.items)
      setHasOlder(data.hasNext)
    } catch (e) {
      showToast(e.message, 'error')
    } finally {
      setLoadingOlder(false)
    }
  }

  async function leave() {
    const owner = room?.owner && room.status === 'OPEN'
    const ok = window.confirm(
      owner
        ? '대화방에서 나가시겠습니까? 방장은 가장 먼저 들어온 참여자에게 넘어갑니다.'
        : '대화방에서 나가시겠습니까? 내 대화방 목록에서 빠집니다.',
    )
    if (!ok) return
    try {
      await leaveRoom(roomId)
      showToast('대화방에서 나왔습니다.')
      navigate('/?scope=MINE')
    } catch (e) {
      showToast(e.message, 'error')
    }
  }

  async function end() {
    if (!window.confirm('대화방을 종료하시겠습니까? 참여자는 지난 메시지만 읽을 수 있고 되돌릴 수 없습니다.')) return
    try {
      await endRoom(roomId)
      reloadRoom()
    } catch (e) {
      showToast(e.message, 'error')
    }
  }

  const back = (
    <Link className="bt-btn bt-btn-quiet bt-btn-sm chat-back" to="/">
      <ArrowLeft className="bt-icon" aria-hidden="true" />
      대화방 목록
    </Link>
  )

  if (joinError) {
    const view = joinErrorView(joinError)
    return (
      <>
        {back}
        <div className="bt-empty" role="alert">
          <h2 className="bt-empty-title">{view.title}</h2>
          <p className="bt-empty-desc">{view.desc}</p>
          {view.retry ? (
            <button type="button" className="bt-btn" onClick={() => setJoinSeq((n) => n + 1)}>
              다시 시도
            </button>
          ) : (
            <Link className="bt-btn" to="/">
              대화방 둘러보기
            </Link>
          )}
        </div>
      </>
    )
  }

  if (!room) {
    return (
      <div className="bt-status" role="status">
        <span className="bt-dots" aria-hidden="true">
          <i />
          <i />
          <i />
        </span>
        대화방에 들어가는 중
      </div>
    )
  }

  const open = room.status === 'OPEN'
  const isOwner = room.owner && open

  return (
    <div className="chat-page">
      {back}
      <header className="chat-head">
        <span className={`bt-mat bt-mat-${spineColor(room.book.isbn13, room.book.title)} chat-head-mat`}>
          <BookCover isbn13={room.book.isbn13} title={room.book.title} thumbnailUrl={room.book.thumbnailUrl} />
        </span>
        <div className="chat-head-body">
          <div className="bt-room-top">
            {room.tags.map((tag) => (
              <span key={tag} className="bt-tag">
                #{tag}
              </span>
            ))}
            {!open && <span className="bt-badge bt-badge-outline">{room.status === 'CLOSED' ? '폐쇄됨' : '종료됨'}</span>}
          </div>
          <h1 className="chat-title">{room.title}</h1>
          <p className="bt-room-book">
            <Link to={`/books/${room.book.isbn13}`}>
              <b>{room.book.title}</b>
            </Link>
            {room.book.author && ` · ${room.book.author}`}
          </p>
        </div>
        <div className="chat-head-actions">
          <span className="bt-room-meta">
            <span>
              <Users className="bt-icon" aria-hidden="true" />
              <b>{room.participantCount}</b>/{room.maxMembers}명
            </span>
          </span>
          <div className="bt-row">
            {isOwner && (
              <>
                <button type="button" className="bt-btn bt-btn-sm" onClick={() => setModal('settings')}>
                  <Settings className="bt-icon" aria-hidden="true" />
                  방 설정
                </button>
                <button type="button" className="bt-btn bt-btn-sm bt-btn-danger" onClick={end}>
                  대화방 종료
                </button>
              </>
            )}
            <button type="button" className="bt-btn bt-btn-sm" onClick={leave}>
              <LogOut className="bt-icon" aria-hidden="true" />
              나가기
            </button>
            {/* 방장은 자기 방을 신고하지 않는다(방장이 아니면 진행·종료·폐쇄 상관없이 신고 가능) */}
            {!room.owner && (
              <ReportButton
                targetType="ROOM"
                targetId={room.roomId}
                targetLabel={room.title}
                className="bt-btn bt-btn-quiet bt-btn-sm"
              />
            )}
          </div>
        </div>
      </header>

      <section className="bt-chat chat-box" aria-label="대화">
        <div ref={scrollerRef} className="chat-scroll" aria-live="polite">
          {hasOlder && (
            <button type="button" className="bt-btn bt-btn-sm chat-older" onClick={loadOlder} disabled={loadingOlder}>
              {loadingOlder ? '불러오는 중' : '이전 메시지 더 보기'}
            </button>
          )}
          {sorted.length === 0 && loaded && (
            <p className="bt-msg-system">첫 메시지를 남겨 대화를 시작해 보세요.</p>
          )}
          <MessageList messages={sorted} myId={member?.memberId} />
        </div>
        <ChatComposer room={room} status={status} fatal={fatal} send={send} showToast={showToast} />
      </section>

      <AsideExtra>
        <ParticipantPanel participants={participants} myId={member?.memberId} count={room.participantCount} />
        <QuickMemo roomId={room.roomId} workId={room.book.workId} />
      </AsideExtra>

      {modal === 'settings' && (
        <RoomFormModal
          room={room}
          onClose={() => setModal(null)}
          onDone={(card) => {
            setModal(null)
            setRoom(card)
            showToast('방 설정을 저장했습니다.')
          }}
        />
      )}
    </div>
  )
}

/** 메시지 목록. 날짜가 바뀌면 구분선, 같은 사람이 이어서 보내면 이름을 한 번만. */
function MessageList({ messages, myId }) {
  return messages.map((m, i) => {
    const prev = messages[i - 1]
    const newDay = !prev || prev.createdAt.slice(0, 10) !== m.createdAt.slice(0, 10)
    const day = newDay && (
      <p key={`day-${m.messageId}`} className="bt-msg-system chat-day">
        {formatDay(m.createdAt)}
      </p>
    )
    if (m.type === 'SYSTEM') {
      return [
        day,
        <p key={m.messageId} className="bt-msg-system">
          {m.content}
        </p>,
      ]
    }
    const mine = m.sender?.memberId === myId
    const continued = !newDay && prev?.type === 'TALK' && prev.sender?.memberId === m.sender?.memberId
    return [
      day,
      <div key={m.messageId} className={`bt-msg${mine ? ' bt-msg-mine' : ''}${continued ? ' chat-continued' : ''}`}>
        {!mine && (
          <span className="bt-avatar" aria-hidden="true">
            {continued ? '' : m.sender?.nickname?.slice(0, 1)}
          </span>
        )}
        <div>
          {!mine && !continued && <div className="bt-msg-name"><MemberLink memberId={m.sender?.memberId} nickname={m.sender?.nickname} newTab /></div>}
          <div className="bt-msg-line">
            <div className="bt-bubble">{m.content}</div>
            <span className="bt-msg-time">{formatTime(m.createdAt)}</span>
          </div>
        </div>
      </div>,
    ]
  })
}

/** 입력창. 진행 중인 방이고 연결돼 있을 때만 보낼 수 있다. 종료·폐쇄된 방은 읽기 전용 안내. */
function ChatComposer({ room, status, fatal, send, showToast }) {
  const [text, setText] = useState('')

  if (room.status !== 'OPEN') {
    return (
      <div className="bt-composer chat-readonly" role="status">
        {room.status === 'CLOSED' ? '관리자가 폐쇄한 대화방입니다.' : '종료된 대화방입니다.'} 지난 메시지만 읽을 수 있습니다.
      </div>
    )
  }
  if (fatal) {
    return (
      <div className="bt-composer chat-readonly" role="alert">
        {fatal === 'LOGIN_REQUIRED' ? '로그인이 만료되어 대화에 연결할 수 없습니다.' : '이 대화방에 연결할 수 없습니다. 목록에서 다시 들어와 주세요.'}
      </div>
    )
  }

  const connected = status === 'connected'

  function submit(event) {
    event.preventDefault()
    const content = text.trim()
    if (!content) return
    if (content.length > MESSAGE_MAX) {
      showToast(`메시지는 ${MESSAGE_MAX}자까지 보낼 수 있습니다.`, 'error')
      return
    }
    if (send(content)) setText('')
  }

  function onKeyDown(event) {
    // Enter는 보내기, Shift+Enter는 줄바꿈. 한글 조합 중 Enter는 무시한다.
    if (event.key !== 'Enter' || event.shiftKey || isComposingEnter(event)) return
    submit(event)
  }

  return (
    <form className="bt-composer chat-composer" onSubmit={submit}>
      <textarea
        className="bt-input chat-input"
        rows={1}
        aria-label="메시지"
        placeholder={connected ? '메시지를 입력하세요 (Shift+Enter 줄바꿈)' : '대화에 연결하는 중입니다'}
        maxLength={MESSAGE_MAX}
        value={text}
        onChange={(e) => setText(e.target.value)}
        onKeyDown={onKeyDown}
      />
      <button type="submit" className="bt-btn bt-btn-primary" disabled={!connected || !text.trim()}>
        보내기
      </button>
      {status === 'reconnecting' && (
        <p className="bt-help chat-conn" role="status">
          연결이 끊겨 다시 연결하는 중입니다.
        </p>
      )}
    </form>
  )
}

/** 오른쪽 영역의 참여자 목록. 방장 먼저(서버 정렬), 나는 "나" 표시. */
function ParticipantPanel({ participants, myId, count }) {
  return (
    <section className="bt-panel chat-people" aria-label="참여자">
      <h2 className="bt-panel-title">참여자 {count}명</h2>
      <ul className="chat-people-list">
        {participants.map((p) => (
          <li key={p.memberId}>
            <span className="bt-avatar" aria-hidden="true">
              {p.nickname.slice(0, 1)}
            </span>
            <span className="chat-people-name">
              <MemberLink memberId={p.memberId} nickname={p.nickname} newTab />
              {p.memberId === myId && <span className="bt-muted"> (나)</span>}
            </span>
            {p.owner && (
              <span className="bt-badge bt-badge-cloth">
                <Crown className="bt-icon" aria-hidden="true" />
                방장
              </span>
            )}
          </li>
        ))}
      </ul>
    </section>
  )
}
