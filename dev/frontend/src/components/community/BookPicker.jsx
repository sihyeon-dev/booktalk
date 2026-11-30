import { Search } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { searchBooks } from '../../api/books'
import { BookCover } from '../BookCover'
import { formatPeople } from '../bookFormat'

/**
 * 책추천 글의 책 고르기 (W-10). 책 검색(api-spec.md 3장)에서 ISBN13이 있는 책만 고를 수 있고,
 * 서버에는 고른 책의 isbn13만 보낸다(api-spec.md 1.5).
 * 글쓰기 폼 안에 있으므로 form을 겹치지 않고, 검색창의 Enter는 글 등록이 아니라 검색이다.
 *
 * @param book 고른 책 { isbn13, title, thumbnailUrl, authors?, translators? } 또는 null
 */
export function BookPicker({ book, onPick, error, errorId }) {
  const [text, setText] = useState('')
  const [search, setSearch] = useState({ status: 'idle', items: [], message: '' })
  const abortRef = useRef(null)

  useEffect(() => () => abortRef.current?.abort(), [])

  function run() {
    const query = text.trim()
    if (!query) {
      setSearch({ status: 'error', items: [], message: '검색어를 입력해 주세요.' })
      return
    }
    abortRef.current?.abort()
    const controller = new AbortController()
    abortRef.current = controller
    setSearch({ status: 'loading', items: [], message: '' })
    searchBooks({ query, size: 20 }, { signal: controller.signal })
      .then((data) => setSearch({ status: 'done', items: data.items, message: '' }))
      .catch((e) => {
        if (!controller.signal.aborted) setSearch({ status: 'error', items: [], message: e.message })
      })
  }

  if (book) {
    const people = formatPeople(book.authors, book.translators)
    return (
      <div className="bt-picked">
        <BookCover isbn13={book.isbn13} title={book.title} thumbnailUrl={book.thumbnailUrl} />
        <div className="picked-body">
          <span className="picked-title">{book.title}</span>
          {people && <span className="picked-meta">{people}</span>}
        </div>
        <button type="button" className="bt-btn bt-btn-sm" onClick={() => onPick(null)}>
          다른 책 고르기
        </button>
      </div>
    )
  }

  return (
    <div className="book-picker">
      <div className="bt-input-row">
        <input
          className="bt-input"
          type="search"
          aria-label="추천할 책 검색"
          aria-invalid={error ? 'true' : undefined}
          aria-describedby={error ? errorId : undefined}
          placeholder="추천할 책의 제목이나 저자를 검색하세요"
          maxLength={100}
          value={text}
          onChange={(e) => setText(e.target.value)}
          onKeyDown={(e) => {
            // 한글 조합 중의 Enter는 글자 확정이므로 검색하지 않는다.
            if (e.key !== 'Enter' || e.nativeEvent.isComposing) return
            e.preventDefault()
            run()
          }}
        />
        <button type="button" className="bt-btn" onClick={run}>
          <Search className="bt-icon" aria-hidden="true" />
          책 찾기
        </button>
      </div>
      {search.status === 'loading' && (
        <p className="book-picker-status" role="status">
          불러오는 중
        </p>
      )}
      {search.status === 'error' && (
        <p className="bt-help bt-help-error" role="alert">
          {search.message}
        </p>
      )}
      {search.status === 'done' && search.items.length === 0 && (
        <p className="book-picker-status" role="status">
          찾는 책이 없습니다. 검색어를 바꿔 보세요.
        </p>
      )}
      {search.items.length > 0 && (
        <ul className="book-picker-results">
          {search.items.map((item, i) => (
            <li key={`${item.isbn13}-${i}`}>
              <BookCover isbn13={item.isbn13} title={item.title} thumbnailUrl={item.thumbnailUrl} />
              <div className="picked-body">
                <span className="picked-title">{item.title}</span>
                <span className="picked-meta">
                  {[formatPeople(item.authors, item.translators), item.publisher].filter(Boolean).join(' · ')}
                </span>
                {!item.selectable && <span className="picked-meta">ISBN이 없어 고를 수 없는 책</span>}
              </div>
              <button
                type="button"
                className="bt-btn bt-btn-sm"
                disabled={!item.selectable}
                aria-label={`${item.title} 고르기`}
                onClick={() => onPick(item)}
              >
                고르기
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}
