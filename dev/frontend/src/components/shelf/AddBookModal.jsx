import { Search, X } from 'lucide-react'
import { useEffect, useId, useRef, useState } from 'react'
import { searchBooks } from '../../api/books'
import { addShelfBook, uploadShelfCover } from '../../api/shelves'
import { BookCover } from '../BookCover'
import { formatDate, formatPeople } from '../bookFormat'
import { CoverChoices } from './CoverChoices'
import { READ_STATUSES } from './shelfFormat'
import '../../styles/shelf.css'

const PAGE_SIZE = 10
const LAST_PAGE = 49 // 카카오는 50페이지까지만 준다(api-spec.md 3장)

/**
 * 책 추가 팝업 W-12 (prd.md 4.4): ① 검색으로 판본 고르기 → ② 표지 → ③ 읽기 상태 → 담기.
 * 책 상세(W-04)에서는 initialBook을 주어 ②부터 시작한다.
 * 표지를 직접 올리면 기본 표지로 담은 뒤 업로드 API를 부른다(담기 API는 UPLOAD를 받지 않음, api-spec.md 5.1).
 *
 * @param onAdded (서재 책, { coverError }) 담은 서재 책을 받는다. 담기는 됐지만 표지 업로드가 실패하면 coverError에
 *   문구가 온다(책은 기본 표지로 담겨 있음). 팝업을 닫는 것은 부르는 쪽이 한다.
 * @param onAlreadyAdded 이미 담은 책이라는 응답(409)을 받았을 때(화면의 표시를 맞추는 데 씀)
 */
export function AddBookModal({ initialBook, onClose, onAdded, onAlreadyAdded }) {
  const [picked, setPicked] = useState(initialBook ?? null)
  const [submitting, setSubmitting] = useState(false)
  const dialogRef = useRef(null)
  const titleId = useId()

  // <dialog>의 showModal은 뒤 화면을 막고 포커스를 팝업 안에 가둔다.
  // showModal은 첫 버튼(닫기)에 포커스를 주므로, 연 다음에 검색 칸으로 옮긴다.
  useEffect(() => {
    const dialog = dialogRef.current
    if (!dialog.open) dialog.showModal()
    dialog.querySelector('[data-autofocus]')?.focus()
    return () => dialog.close()
  }, [])

  return (
    <dialog
      ref={dialogRef}
      className="shelf-dialog"
      aria-labelledby={titleId}
      onCancel={(e) => {
        e.preventDefault() // Esc: 상태로 닫는다
        if (!submitting) onClose()
      }}
      // 브라우저가 스스로 닫은 경우. 개발 모드의 effect 재실행처럼 다시 열린 상태면 무시한다.
      onClose={() => {
        if (!dialogRef.current?.open) onClose()
      }}
    >
      <div className="bt-modal">
        <div className="bt-modal-head">
          <h2 id={titleId} className="bt-modal-title">
            {initialBook ? '내 서재에 담기' : '책 추가'}
          </h2>
          <button type="button" className="bt-iconbtn" aria-label="닫기" disabled={submitting} onClick={onClose}>
            <X className="bt-icon" aria-hidden="true" />
          </button>
        </div>
        {/* 검색 단계는 고른 뒤에도 남겨 두어 "다시 고르기"에서 검색 결과가 그대로 보인다 */}
        {!initialBook && <PickStep hidden={Boolean(picked)} onPick={setPicked} />}
        {picked && (
          <ConfirmStep
            key={picked.isbn13}
            book={picked}
            submitting={submitting}
            setSubmitting={setSubmitting}
            onBack={initialBook ? null : () => setPicked(null)}
            onClose={onClose}
            onAdded={onAdded}
            onAlreadyAdded={onAlreadyAdded}
          />
        )}
      </div>
    </dialog>
  )
}

/** ① 카카오 검색으로 판본 고르기. 이미 담은 판본과 ISBN13이 없는 책은 고를 수 없다. */
function PickStep({ hidden, onPick }) {
  const [text, setText] = useState('')
  const [result, setResult] = useState({ query: '', items: [], nextPage: 0, hasNext: false })
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState(null)
  const requestRef = useRef(null)

  useEffect(() => () => requestRef.current?.abort(), [])

  async function load(query, page) {
    requestRef.current?.abort()
    const controller = new AbortController()
    requestRef.current = controller
    setLoading(true)
    setError(null)
    if (page === 0) setResult({ query, items: [], nextPage: 0, hasNext: false })
    try {
      const data = await searchBooks({ query, page, size: PAGE_SIZE }, { signal: controller.signal })
      // 카카오가 페이지 사이에 같은 책을 다시 줄 수 있어 key는 페이지·순번으로 만든다.
      const items = data.items.map((book, i) => ({ ...book, key: `${page}-${i}` }))
      setResult((prev) => ({
        query,
        items: page === 0 ? items : [...prev.items, ...items],
        nextPage: page + 1,
        hasNext: data.hasNext && page < LAST_PAGE,
      }))
      setLoading(false)
    } catch (e) {
      if (controller.signal.aborted) return
      setError({
        message: e.code === 'TOO_MANY_REQUESTS' ? '검색을 너무 자주 했습니다. 1분 뒤에 다시 검색해 주세요.' : e.message,
        retry: true,
      })
      setLoading(false)
    }
  }

  function submit(event) {
    event.preventDefault()
    const query = text.trim()
    if (!query) {
      setError({ message: '검색어를 입력해 주세요.', retry: false })
      return
    }
    load(query, 0)
  }

  const searched = result.query !== ''
  const empty = searched && !loading && !error && result.items.length === 0

  return (
    <div className="bt-modal-body shelf-pick" hidden={hidden}>
      <form className="bt-input-row" role="search" onSubmit={submit} noValidate>
        <input
          data-autofocus
          className="bt-input"
          type="search"
          aria-label="담을 책 검색어"
          placeholder="제목, 저자, ISBN으로 찾기"
          maxLength={100}
          value={text}
          onChange={(e) => setText(e.target.value)}
        />
        <button type="submit" className="bt-btn shelf-search-btn">
          <Search className="bt-icon" aria-hidden="true" />
          검색
        </button>
      </form>

      <div className="shelf-results" aria-live="polite">
        {!searched && !error && <p className="bt-status">서재에 담을 책을 검색해 주세요.</p>}
        {empty && <p className="bt-status">찾는 책이 없습니다. 검색어를 확인해 주세요.</p>}
        {result.items.length > 0 && (
          <ul>
            {result.items.map((book) => (
              <li key={book.key}>
                <ResultRow book={book} onPick={onPick} />
              </li>
            ))}
          </ul>
        )}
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
            {error.retry && (
              <button type="button" className="bt-btn bt-btn-sm" onClick={() => load(result.query, result.nextPage)}>
                다시 시도
              </button>
            )}
          </div>
        )}
        {!loading && !error && result.hasNext && (
          <div className="bt-status">
            <button type="button" className="bt-btn bt-btn-sm" onClick={() => load(result.query, result.nextPage)}>
              더 보기
            </button>
          </div>
        )}
      </div>
    </div>
  )
}

function ResultRow({ book, onPick }) {
  const reason = !book.selectable ? 'ISBN이 없어 담을 수 없는 책' : book.inMyShelf ? '이미 담은 책' : null
  const meta = [formatPeople(book.authors, book.translators), book.publisher, formatDate(book.publishedDate)]
    .filter(Boolean)
    .join(' · ')

  return (
    <button type="button" className="shelf-result" disabled={Boolean(reason)} onClick={() => onPick(book)}>
      <BookCover isbn13={book.isbn13} title={book.title} thumbnailUrl={book.thumbnailUrl} />
      <span className="shelf-result-body">
        <span className="shelf-result-title">{book.title}</span>
        {meta && <span className="shelf-result-meta">{meta}</span>}
        {reason && <span className="bt-badge bt-badge-outline">{reason}</span>}
      </span>
    </button>
  )
}

/** ② 표지와 ③ 읽기 상태를 정하고 담는다. */
function ConfirmStep({ book, submitting, setSubmitting, onBack, onClose, onAdded, onAlreadyAdded }) {
  const hasThumbnail = Boolean(book.thumbnailUrl)
  const [coverSource, setCoverSource] = useState(hasThumbnail ? 'KAKAO' : 'NONE')
  const [coverFile, setCoverFile] = useState(null)
  const [readStatus, setReadStatus] = useState('BEFORE')
  const [error, setError] = useState(null)
  const people = formatPeople(book.authors, book.translators)

  async function submit(event) {
    event.preventDefault()
    if (submitting) return
    setSubmitting(true)
    setError(null)
    try {
      const uploading = coverSource === 'UPLOAD' && coverFile
      const added = await addShelfBook({
        isbn13: book.isbn13,
        coverSource: uploading ? 'NONE' : coverSource,
        readStatus,
      })
      if (!uploading) {
        setSubmitting(false)
        onAdded(added, {})
        return
      }
      try {
        const uploaded = await uploadShelfCover(added.shelfBookId, coverFile)
        setSubmitting(false)
        // 완독으로 담았으면 해금 알림(unlocked)은 담기 응답에만 있다
        onAdded({ ...uploaded, unlocked: added.unlocked }, {})
      } catch (e) {
        setSubmitting(false)
        onAdded(added, { coverError: e.message })
      }
    } catch (e) {
      setSubmitting(false)
      setError(e.message)
      if (e.code === 'ALREADY_IN_LIBRARY') onAlreadyAdded?.()
    }
  }

  return (
    <form onSubmit={submit}>
      <div className="bt-modal-body">
        <div className="bt-picked">
          <BookCover isbn13={book.isbn13} title={book.title} thumbnailUrl={book.thumbnailUrl} />
          <div className="shelf-picked-body">
            <span className="shelf-result-title">{book.title}</span>
            {people && <span className="shelf-result-meta">{people}</span>}
          </div>
          {onBack && (
            <button type="button" className="bt-btn bt-btn-sm" disabled={submitting} onClick={onBack}>
              다시 고르기
            </button>
          )}
        </div>

        <fieldset className="shelf-fieldset">
          <legend className="bt-label">서재에서 보일 표지</legend>
          <CoverChoices
            isbn13={book.isbn13}
            title={book.title}
            kakaoUrl={hasThumbnail ? book.thumbnailUrl : null}
            value={coverSource}
            file={coverFile}
            disabled={submitting}
            onChange={(value, file) => {
              setCoverSource(value)
              setCoverFile(file)
            }}
          />
        </fieldset>

        <fieldset className="shelf-fieldset">
          <legend className="bt-label">읽기 상태</legend>
          <div className="bt-sort">
            {READ_STATUSES.map((s) => (
              <button
                key={s.value}
                type="button"
                aria-pressed={readStatus === s.value}
                onClick={() => setReadStatus(s.value)}
              >
                {s.label}
              </button>
            ))}
          </div>
          {readStatus === 'DONE' && <p className="bt-help">완독 1회가 오늘 날짜로 기록됩니다.</p>}
        </fieldset>

        {error && (
          <p className="bt-help bt-help-error" role="alert">
            {error}
          </p>
        )}
      </div>
      <div className="bt-modal-foot">
        <button type="button" className="bt-btn" disabled={submitting} onClick={onClose}>
          취소
        </button>
        <button type="submit" className="bt-btn bt-btn-primary" disabled={submitting}>
          {submitting ? '담는 중' : '서재에 담기'}
        </button>
      </div>
    </form>
  )
}
