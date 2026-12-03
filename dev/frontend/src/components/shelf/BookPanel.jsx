import { ArrowLeft, ArrowRight, RotateCw, Trash2, X } from 'lucide-react'
import { useId, useState } from 'react'
import { Link } from 'react-router'
import { BookCover } from '../BookCover'
import { formatDate } from '../bookFormat'
import { BookNotes } from '../note/BookNotes'
import { RereadGuide } from '../note/RereadGuide'
import { READ_STATUSES, REVIEW_MAX } from './shelfFormat'

/**
 * 책 패널(W-11 오른쪽, prd.md 4.4): 고른 책의 읽기 상태·완독 기록·한줄평·꽂힌 자리·빼기.
 * 다른 책을 고르면 부모가 key를 바꿔 입력 중인 값과 확인 상태를 새로 시작한다.
 * 독서 노트·재독 가이드는 ⑦·⑧에서 붙인다.
 */
export function BookPanel({ item, position, total, moveDisabled, onClose, onUpdate, onFinish, onRemove, onMove }) {
  const { book } = item
  // 한 번에 한 요청만: 완독 버튼을 두 번 눌러 회독 수가 두 번 오르지 않게 한다.
  const [busy, setBusy] = useState(false)

  async function run(action) {
    if (busy) return
    setBusy(true)
    try {
      await action()
    } finally {
      setBusy(false)
    }
  }

  function changeStatus(status) {
    if (status === item.readStatus) return
    const label = READ_STATUSES.find((s) => s.value === status).label
    const message = status === 'DONE' ? '완독을 기록했습니다.' : `'${label}'(으)로 바꿨습니다.`
    run(() => onUpdate(item.shelfBookId, { readStatus: status }, message))
  }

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
        <div className="bt-sort" role="group" aria-label="읽기 상태">
          {READ_STATUSES.map((s) => (
            <button
              key={s.value}
              type="button"
              aria-pressed={item.readStatus === s.value}
              disabled={busy}
              onClick={() => changeStatus(s.value)}
            >
              {s.label}
            </button>
          ))}
        </div>
        <p className="shelf-panel-meta">
          {item.readCount > 0
            ? `${item.readCount}회 완독 · 최근 ${formatDate(item.lastFinishedDate)}`
            : '완독으로 바꾸면 완독 1회가 기록됩니다.'}
        </p>
        {item.readStatus === 'DONE' && (
          <button
            type="button"
            className="bt-btn bt-btn-sm"
            disabled={busy}
            onClick={() => run(() => onFinish(item.shelfBookId))}
          >
            <RotateCw className="bt-icon" aria-hidden="true" />
            다시 완독 (+1회)
          </button>
        )}
      </div>

      <ReviewForm
        saved={item.oneLineReview ?? ''}
        busy={busy}
        onSave={(review) =>
          run(() =>
            onUpdate(
              item.shelfBookId,
              { oneLineReview: review },
              review.trim() ? '한줄평을 저장했습니다.' : '한줄평을 지웠습니다.',
            ),
          )
        }
      />

      <div className="shelf-panel-section">
        <h3 className="bt-label">꽂힌 자리</h3>
        <div className="shelf-panel-move">
          <button
            type="button"
            className="bt-btn bt-btn-sm"
            disabled={moveDisabled || position === 0}
            onClick={() => onMove(item.shelfBookId, position - 1)}
          >
            <ArrowLeft className="bt-icon" aria-hidden="true" />
            앞으로
          </button>
          <span className="shelf-panel-meta" aria-live="polite">
            {position + 1} / {total}번째
          </span>
          <button
            type="button"
            className="bt-btn bt-btn-sm"
            disabled={moveDisabled || position === total - 1}
            onClick={() => onMove(item.shelfBookId, position + 2)}
          >
            뒤로
            <ArrowRight className="bt-icon" aria-hidden="true" />
          </button>
        </div>
      </div>

      <BookNotes workId={book.workId} />
      <RereadGuide key={book.workId} workId={book.workId} />

      <RemoveButton busy={busy} onRemove={() => run(() => onRemove(item.shelfBookId))} />
    </section>
  )
}

export function ReviewForm({ saved, busy, onSave }) {
  const [text, setText] = useState(saved)
  const id = useId()
  const changed = text.trim() !== saved

  function submit(event) {
    event.preventDefault()
    if (!changed || busy) return
    setText(text.trim()) // 서버도 앞뒤 공백을 빼고 저장한다
    onSave(text)
  }

  return (
    <form className="shelf-panel-section" onSubmit={submit}>
      <label className="bt-label" htmlFor={id}>
        한줄평
      </label>
      <textarea
        id={id}
        className="bt-input shelf-review"
        rows={2}
        maxLength={REVIEW_MAX}
        placeholder="이 책을 한 줄로 남겨 보세요"
        value={text}
        onChange={(e) => setText(e.target.value.replace(/\n/g, ' '))}
      />
      <div className="shelf-review-foot">
        <span className="shelf-panel-meta">
          {text.length} / {REVIEW_MAX}
        </span>
        <button type="submit" className="bt-btn bt-btn-sm" disabled={!changed || busy}>
          저장
        </button>
      </div>
    </form>
  )
}

/** 되돌릴 수 없으므로 한 번 더 묻는다. */
export function RemoveButton({ busy, onRemove }) {
  const [asking, setAsking] = useState(false)

  if (!asking) {
    return (
      <button type="button" className="bt-btn bt-btn-quiet bt-btn-sm shelf-remove" onClick={() => setAsking(true)}>
        <Trash2 className="bt-icon" aria-hidden="true" />
        서재에서 빼기
      </button>
    )
  }

  return (
    <div className="shelf-remove-confirm" role="group" aria-label="서재에서 빼기 확인">
      <p>서재에서 빼면 이 책의 한줄평과 완독 기록도 지워집니다.</p>
      <div className="bt-row">
        <button type="button" className="bt-btn bt-btn-danger bt-btn-sm" disabled={busy} onClick={onRemove}>
          빼기
        </button>
        <button type="button" className="bt-btn bt-btn-sm" disabled={busy} onClick={() => setAsking(false)}>
          취소
        </button>
      </div>
    </div>
  )
}
