import { MessageCircle, Users } from 'lucide-react'
import { Link } from 'react-router'
import { useAuth } from '../auth/authContext'
import { BookCover } from '../components/BookCover'
import { spineColor } from '../components/bookFormat'

// 최근 메시지가 이 시간 안이면 "지금 대화 중"으로 표시한다(제안).
const HOT_MINUTES = 10

function isHot(lastMessage) {
  if (!lastMessage?.createdAt) return false
  // 서버 시각은 한국 시간, 오프셋 없음(api-spec.md 1.1). 브라우저도 한국 시간이라 그대로 비교한다.
  const sent = new Date(lastMessage.createdAt.slice(0, 19)).getTime()
  return Date.now() - sent < HOT_MINUTES * 60 * 1000
}

/**
 * 대화방 카드 (디자인 시스템 RoomCard, prd.md 4.3). 비회원에게도 보이는 "겉" 정보.
 * - 탐색·책 상세: 카드 전체가 입장 링크. 비회원이 누르면 이동하지 않고 그 자리에서 로그인 안내(prd.md 3장 1번).
 * - 내 대화방(actions 있음): "입장"·"나가기" 버튼. 종료·폐쇄된 방은 흐리게.
 */
export function RoomCard({ room, actions }) {
  const { isMember, requireLogin } = useAuth()
  const closed = room.status !== 'OPEN'
  const hot = !closed && isHot(room.lastMessage)

  const body = (
    <>
      <span className={`bt-mat bt-mat-${spineColor(room.book.isbn13, room.book.title)}`}>
        <BookCover isbn13={room.book.isbn13} title={room.book.title} thumbnailUrl={room.book.thumbnailUrl} />
      </span>
      <span className="bt-room-body">
        <span className="bt-room-top">
          {room.tags.map((tag) => (
            <span key={tag} className="bt-tag">
              #{tag}
            </span>
          ))}
          <span className="bt-row room-badges">
            {room.joined && !actions && <span className="bt-badge bt-badge-live">참여 중</span>}
            {room.owner && <span className="bt-badge bt-badge-cloth">방장</span>}
            {closed && <span className="bt-badge bt-badge-outline">{room.status === 'CLOSED' ? '폐쇄됨' : '종료됨'}</span>}
          </span>
        </span>
        <h3 className="bt-room-title">{room.title}</h3>
        <span className="bt-room-book">
          <b>{room.book.title}</b>
          {room.book.author && ` · ${room.book.author}`}
        </span>
        <p className="bt-room-last">
          {room.lastMessage ? (
            <>
              <b>{room.lastMessage.nickname}</b> {room.lastMessage.content}
            </>
          ) : (
            '아직 대화가 없습니다'
          )}
        </p>
        <span className="bt-room-meta">
          <span>
            <Users className="bt-icon" aria-hidden="true" />
            <b>{room.participantCount}</b>/{room.maxMembers}명
          </span>
          <span>
            <MessageCircle className="bt-icon" aria-hidden="true" />
            메시지 <b>{room.messageCount}</b>
          </span>
          {hot && (
            <span className="bt-room-hot">
              <span className="bt-live-dot sm" aria-hidden="true" />
              지금 대화 중
            </span>
          )}
        </span>
        {actions && <span className="bt-room-actions">{actions}</span>}
      </span>
    </>
  )

  const className = `bt-room bt-room-mat${closed ? ' bt-room-closed' : ''}`
  if (actions) {
    return <article className={className}>{body}</article>
  }
  return (
    <Link
      className={className}
      to={`/rooms/${room.roomId}`}
      onClick={(event) => {
        if (isMember) return
        event.preventDefault()
        requireLogin('대화방에 들어가려면 로그인해 주세요.')
      }}
    >
      {body}
    </Link>
  )
}
