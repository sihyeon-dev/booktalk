import { Heart } from 'lucide-react'
import { useState } from 'react'
import { likeShelf, unlikeShelf } from '../../api/shelves'
import { useAuth } from '../../auth/authContext'
import { useToast } from '../toastContext'

const LIKE_LOGIN = '좋아요를 누르려면 로그인해 주세요.'

/**
 * 다른 사람 서재의 좋아요 버튼 (W-14, prd.md 4.5). 누르면 좋아요, 다시 누르면 취소.
 * 비회원은 로그인 안내를 띄운다. 내 서재에서는 부모가 이 버튼을 그리지 않는다(본인 서재 제외).
 * onChange({ liked, likeCount })로 바뀐 값을 부모 화면(통계의 "받은 좋아요")에 알린다.
 */
export function ShelfLikeButton({ shelfId, liked, likeCount, onChange }) {
  const { isMember, requireLogin } = useAuth()
  const { showToast } = useToast()
  const [busy, setBusy] = useState(false)

  async function toggle() {
    if (!isMember) {
      requireLogin(LIKE_LOGIN)
      return
    }
    if (busy) return
    setBusy(true)
    try {
      if (liked) {
        await unlikeShelf(shelfId)
        onChange({ liked: false, likeCount: Math.max(0, likeCount - 1) })
      } else {
        onChange(await likeShelf(shelfId))
      }
    } catch (e) {
      // 다른 창에서 이미 누른 경우: 버튼만 "좋아요 함"으로 맞춘다.
      if (e.code === 'ALREADY_LIKED') onChange({ liked: true, likeCount })
      showToast(e.message, 'error')
    } finally {
      setBusy(false)
    }
  }

  return (
    <button
      type="button"
      className={`bt-btn bt-btn-sm${liked ? ' shelf-liked' : ''}`}
      aria-pressed={liked}
      aria-label={liked ? `좋아요 ${likeCount}개, 누르면 취소합니다` : `좋아요 ${likeCount}개, 누르면 좋아요를 누릅니다`}
      disabled={busy}
      onClick={toggle}
    >
      <Heart className="bt-icon" aria-hidden="true" />
      좋아요 {likeCount}
    </button>
  )
}
