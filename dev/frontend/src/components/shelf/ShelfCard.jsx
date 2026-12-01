import { BookOpen, Heart } from 'lucide-react'
import { Link } from 'react-router'
// 홈 위젯처럼 서재 화면 밖에서도 쓰이므로 카드가 직접 불러온다(AddBookModal과 같은 방식).
import '../../styles/shelf.css'

/**
 * 서재 탐색 카드(W-13): 주인 닉네임, 담은 책 수, 받은 좋아요, 최근 담은 책 5권의 책등 미리보기 (prd.md 4.5).
 * 책등 색은 서버가 담을 때 정해 둔 값(spineColor, "#RRGGBB")을 그대로 쓴다.
 * compact는 홈 "구경해 볼 서재" 위젯처럼 좁은 곳에 둘 때.
 */
export function ShelfCard({ shelf, compact = false }) {
  return (
    <Link className={`shelf-card${compact ? ' shelf-card-compact' : ''}`} to={`/shelves/${shelf.shelfId}`}>
      <span className="shelf-card-spines" aria-hidden="true">
        {shelf.spinePreview.map((spine, i) => (
          <i key={i} style={{ backgroundColor: spine.spineColor }} title={spine.title} />
        ))}
      </span>
      <span className="shelf-card-body">
        <span className="shelf-card-name">{shelf.nickname}의 서재</span>
        <span className="shelf-card-meta">
          <span>
            <BookOpen className="bt-icon" aria-hidden="true" />
            <b>{shelf.bookCount}</b>권
          </span>
          <span>
            <Heart className="bt-icon" aria-hidden="true" />
            <b>{shelf.likeCount}</b>
          </span>
        </span>
        {!compact && shelf.spinePreview.length > 0 && (
          <span className="shelf-card-recent">최근 담은 책: {shelf.spinePreview[0].title}</span>
        )}
      </span>
    </Link>
  )
}
