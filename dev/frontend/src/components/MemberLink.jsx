import { Link } from 'react-router'
import { useAuth } from '../auth/authContext'

/**
 * 닉네임을 눌러 그 사람의 서재로 간다(prd.md 4.5 진입 경로, api-spec.md 5.2 "회원의 서재 찾기").
 * memberId만 알면 되고, 비공개 서재는 서재 화면이 "비공개 서재입니다"로 안내한다.
 * 내 닉네임은 내 서재(/shelf)로 보낸다. 채팅처럼 떠나면 안 되는 화면은 newTab으로 새 탭에서 연다.
 * 닉네임 글자 모양은 바깥 요소의 스타일을 그대로 따른다(밑줄은 마우스를 올릴 때만).
 */
export function MemberLink({ memberId, nickname, newTab = false, className = '' }) {
  const { member } = useAuth()
  if (memberId == null) return <>{nickname}</>
  const mine = member?.memberId === memberId
  return (
    <Link
      className={`member-link ${className}`.trim()}
      to={mine ? '/shelf' : `/members/${memberId}/shelf`}
      title={mine ? '내 서재' : `${nickname}님의 서재 구경하기`}
      {...(newTab ? { target: '_blank', rel: 'noopener' } : {})}
    >
      {nickname}
    </Link>
  )
}
