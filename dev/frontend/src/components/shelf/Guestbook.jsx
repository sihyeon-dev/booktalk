import { useEffect, useId, useState } from 'react'
import { useSearchParams } from 'react-router'
import { createGuestbook, deleteGuestbook, fetchGuestbook } from '../../api/shelves'
import { useAuth } from '../../auth/authContext'
import { ConfirmDialog } from '../ConfirmDialog'
import { Pagination } from '../Pagination'
import { useToast } from '../toastContext'
import { MemberLink } from '../MemberLink'

const MAX = 300
const PAGE_SIZE = 10
const WRITE_LOGIN = '방명록을 남기려면 로그인해 주세요.'

/** "2026.11.26 14:03" (서버 시각은 한국 시간, 오프셋 없음, api-spec.md 1.1) */
function formatDateTime(value) {
  return `${value.slice(0, 10).replaceAll('-', '.')} ${value.slice(11, 16)}`
}

/**
 * 다른 사람 서재의 방명록 (W-14, prd.md 4.5, api-spec.md 5.2). 최신순, 페이지 번호.
 * 페이지는 주소(?gb=2)에 둔다. 글을 남기면 1쪽으로, 지우면 지금 쪽을 다시 부른다(비면 앞쪽으로).
 * 읽기는 누구나, 쓰기는 회원(비회원은 입력칸을 누르면 로그인 안내), 지우기는 작성자·서재 주인·관리자.
 */
export function Guestbook({ shelfId }) {
  const [searchParams, setSearchParams] = useSearchParams()
  const page = Math.max(1, Number.parseInt(searchParams.get('gb') ?? '1', 10) || 1)
  const [reloadSeq, setReloadSeq] = useState(0)
  const requestKey = `${shelfId}#${page}#${reloadSeq}`
  const [result, setResult] = useState({ key: null, data: null, error: null })

  useEffect(() => {
    const controller = new AbortController()
    fetchGuestbook(shelfId, { page: page - 1, size: PAGE_SIZE }, { signal: controller.signal })
      .then((data) => setResult({ key: requestKey, data, error: null }))
      .catch((error) => {
        if (!controller.signal.aborted) setResult({ key: requestKey, data: null, error })
      })
    return () => controller.abort()
  }, [shelfId, page, requestKey])

  const loaded = result.key === requestKey
  const { data, error } = loaded ? result : { data: null, error: null }
  const reload = () => setReloadSeq((n) => n + 1)

  /** target쪽의 주소 검색어. 1쪽이면 gb를 뺀다(다른 검색어는 그대로) */
  function searchFor(target) {
    const next = new URLSearchParams(searchParams)
    if (target <= 1) next.delete('gb')
    else next.set('gb', String(target))
    const query = next.toString()
    return query ? `?${query}` : ''
  }

  const goPage = (target) => setSearchParams(searchFor(target), { replace: true })
  const makeLink = (target) => ({ search: searchFor(target) })

  return (
    <section className="shelf-guestbook" aria-labelledby="guestbook-title">
      <h2 id="guestbook-title" className="bt-h2">
        방명록{data && <span className="shelf-guestbook-count"> {data.totalElements}</span>}
      </h2>

      <GuestbookForm
        shelfId={shelfId}
        onCreated={() => {
          if (page === 1) reload()
          else goPage(1)
        }}
      />

      {error ? (
        <div className="bt-status" role="alert">
          {error.message}
          <button type="button" className="bt-btn bt-btn-sm" onClick={reload}>
            다시 시도
          </button>
        </div>
      ) : !data ? (
        <div className="bt-status" role="status">
          <span className="bt-dots" aria-hidden="true">
            <i />
            <i />
            <i />
          </span>
          불러오는 중
        </div>
      ) : data.items.length === 0 ? (
        page > 1 && data.totalPages > 0 ? (
          <PageGone onBack={() => goPage(data.totalPages)} />
        ) : (
          <p className="shelf-guestbook-empty">아직 방명록이 없습니다. 첫 인사를 남겨 보세요.</p>
        )
      ) : (
        <>
          <ul className="shelf-guestbook-list">
            {data.items.map((entry) => (
              <GuestbookItem
                key={entry.guestbookId}
                entry={entry}
                onDeleted={() => {
                  if (data.items.length === 1 && page > 1) goPage(page - 1)
                  else reload()
                }}
              />
            ))}
          </ul>
          <Pagination page={page} totalPages={data.totalPages} makeLink={makeLink} />
        </>
      )}
    </section>
  )
}

/** 주소의 쪽 번호가 마지막 쪽보다 뒤일 때 */
function PageGone({ onBack }) {
  return (
    <div className="bt-status">
      이 쪽에는 방명록이 없습니다.
      <button type="button" className="bt-btn bt-btn-sm" onClick={onBack}>
        마지막 쪽으로
      </button>
    </div>
  )
}

function GuestbookItem({ entry, onDeleted }) {
  const { showToast } = useToast()
  const [confirming, setConfirming] = useState(false)
  const [busy, setBusy] = useState(false)

  async function remove() {
    setBusy(true)
    try {
      await deleteGuestbook(entry.guestbookId)
      showToast('방명록을 삭제했습니다.')
      setConfirming(false)
      onDeleted()
    } catch (e) {
      showToast(e.code === 'NOT_FOUND' ? '이미 삭제된 방명록입니다.' : e.message, 'error')
      setConfirming(false)
      if (e.code === 'NOT_FOUND') onDeleted()
    } finally {
      setBusy(false)
    }
  }

  return (
    <li className="shelf-guestbook-item">
      <div className="shelf-guestbook-head">
        <b className="shelf-guestbook-writer"><MemberLink memberId={entry.writer.memberId} nickname={entry.writer.nickname} /></b>
        <span className="shelf-guestbook-time">{formatDateTime(entry.createdAt)}</span>
        {entry.deletable && (
          <button
            type="button"
            className="bt-btn bt-btn-quiet bt-btn-sm shelf-guestbook-delete"
            onClick={() => setConfirming(true)}
          >
            삭제
          </button>
        )}
      </div>
      <p className="shelf-guestbook-content">{entry.content}</p>
      {confirming && (
        <ConfirmDialog
          title="방명록을 삭제할까요?"
          description="삭제한 방명록은 되돌릴 수 없습니다."
          confirmLabel="삭제하기"
          busy={busy}
          onConfirm={remove}
          onCancel={() => setConfirming(false)}
        />
      )}
    </li>
  )
}

/** 방명록 쓰기. 비회원은 입력칸을 누르는 순간 로그인 안내를 받는다(작성 전에 안내, prd.md 3장). */
function GuestbookForm({ shelfId, onCreated }) {
  const { isMember, requireLogin } = useAuth()
  const { showToast } = useToast()
  const [text, setText] = useState('')
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const errorId = useId()

  async function submit(event) {
    event.preventDefault()
    if (!isMember) {
      requireLogin(WRITE_LOGIN)
      return
    }
    if (submitting) return
    if (!text.trim()) {
      setError('방명록 내용을 입력해 주세요.')
      return
    }
    setSubmitting(true)
    setError('')
    try {
      await createGuestbook(shelfId, text)
      setText('')
      showToast('방명록을 남겼습니다.')
      onCreated()
    } catch (e) {
      setError(e.errors?.[0]?.message ?? e.message)
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <form className="shelf-guestbook-form" onSubmit={submit} noValidate>
      <textarea
        className="bt-input shelf-guestbook-input"
        aria-label="방명록 내용"
        aria-invalid={error ? 'true' : undefined}
        aria-describedby={error ? errorId : undefined}
        placeholder={isMember ? '서재 주인에게 한마디 남겨 보세요' : WRITE_LOGIN}
        maxLength={MAX}
        rows={2}
        readOnly={!isMember}
        value={text}
        onChange={(e) => setText(e.target.value)}
        onClick={() => {
          if (!isMember) requireLogin(WRITE_LOGIN)
        }}
      />
      {error && (
        <p id={errorId} className="bt-help bt-help-error" role="alert">
          {error}
        </p>
      )}
      <div className="shelf-guestbook-foot">
        {isMember && (
          <span className="shelf-guestbook-length">
            {text.length}/{MAX}
          </span>
        )}
        <button type="submit" className="bt-btn bt-btn-primary bt-btn-sm" disabled={submitting}>
          남기기
        </button>
      </div>
    </form>
  )
}
