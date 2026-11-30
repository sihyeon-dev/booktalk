import { useEffect, useId, useState } from 'react'
import { createComment, deleteComment, fetchComments, updateComment } from '../../api/posts'
import { useAuth } from '../../auth/authContext'
import { ConfirmDialog } from '../ConfirmDialog'
import { useToast } from '../toastContext'
import { Loading } from './ListStates'
import { formatDateTime } from './postFormat'

const MAX = 500
const WRITE_LOGIN = '댓글을 쓰려면 로그인해 주세요.'
const REPORT_LOGIN = '신고하려면 로그인해 주세요.'

/** 서버 오류를 댓글 칸에 보여 줄 문구로 */
function messageOf(error) {
  return error.errors?.[0]?.message ?? error.message
}

/**
 * 글 상세의 댓글 (W-09, prd.md 4.7). 댓글은 전부 오래된 순으로 받는다.
 * 쓰기·고치기·지우기는 목록을 다시 부르지 않고 응답으로 바꾼다. 댓글 수가 바뀌면 onCountChange를 부른다.
 */
export function CommentSection({ postId, onCountChange }) {
  const [reloadSeq, setReloadSeq] = useState(0)
  const [result, setResult] = useState({ comments: null, error: null })
  const { comments, error } = result

  useEffect(() => {
    const controller = new AbortController()
    fetchComments(postId, { signal: controller.signal })
      .then((data) => setResult({ comments: data, error: null }))
      .catch((e) => {
        if (!controller.signal.aborted) setResult({ comments: null, error: e })
      })
    return () => controller.abort()
  }, [postId, reloadSeq])

  const reload = () => setReloadSeq((n) => n + 1)
  const change = (update) => setResult((r) => (r.comments ? { ...r, comments: update(r.comments) } : r))
  const count = comments?.filter((c) => !c.deleted).length

  return (
    <section className="comments" aria-labelledby="comments-title">
      <h2 id="comments-title" className="bt-h2">
        댓글{count != null && <span className="comments-count"> {count}</span>}
      </h2>

      {error ? (
        <div className="bt-status" role="alert">
          {error.message}
          <button
            type="button"
            className="bt-btn bt-btn-sm"
            onClick={() => {
              setResult({ comments: null, error: null })
              reload()
            }}
          >
            다시 시도
          </button>
        </div>
      ) : !comments ? (
        <Loading />
      ) : comments.length === 0 ? (
        <p className="comments-empty">아직 댓글이 없습니다. 첫 댓글을 남겨 보세요.</p>
      ) : (
        <ul className="comment-list">
          {comments.map((comment) => (
            <CommentItem
              key={comment.commentId}
              comment={comment}
              onSaved={(saved) => change((list) => list.map((c) => (c.commentId === saved.commentId ? saved : c)))}
              onDeleted={(id) => {
                change((list) =>
                  list.map((c) =>
                    c.commentId === id ? { ...c, deleted: true, writer: null, content: '', mine: false } : c,
                  ),
                )
                onCountChange()
              }}
              onGone={reload}
            />
          ))}
        </ul>
      )}

      {comments && (
        <CommentForm
          postId={postId}
          onCreated={(created) => {
            change((list) => [...list, created])
            onCountChange()
          }}
        />
      )}
    </section>
  )
}

function CommentItem({ comment, onSaved, onDeleted, onGone }) {
  const { isMember, requireLogin } = useAuth()
  const { showToast } = useToast()
  const [editing, setEditing] = useState(false)
  const [confirming, setConfirming] = useState(false)
  const [busy, setBusy] = useState(false)

  if (comment.deleted) {
    return (
      <li className="comment comment-deleted">
        <p>삭제된 댓글입니다</p>
      </li>
    )
  }

  async function remove() {
    setBusy(true)
    try {
      await deleteComment(comment.commentId)
      showToast('댓글을 삭제했습니다.')
      onDeleted(comment.commentId)
    } catch (e) {
      showToast(e.message, 'error')
      if (e.code === 'NOT_FOUND') onGone()
    } finally {
      setBusy(false)
      setConfirming(false)
    }
  }

  // 신고 팝업(W-07)은 ⑦에서 붙인다.
  function report() {
    if (!isMember) {
      requireLogin(REPORT_LOGIN)
      return
    }
    showToast('신고는 곧 열립니다.')
  }

  const edited = comment.updatedAt !== comment.createdAt

  return (
    <li className="comment">
      <div className="comment-head">
        <b className="comment-writer">{comment.writer.nickname}</b>
        <span className="comment-time">
          {formatDateTime(comment.createdAt)}
          {edited && ' (수정됨)'}
        </span>
        <span className="comment-actions">
          {comment.mine ? (
            !editing && (
              <>
                <button type="button" className="bt-btn bt-btn-quiet bt-btn-sm" onClick={() => setEditing(true)}>
                  수정
                </button>
                <button type="button" className="bt-btn bt-btn-quiet bt-btn-sm" onClick={() => setConfirming(true)}>
                  삭제
                </button>
              </>
            )
          ) : (
            <button type="button" className="bt-btn bt-btn-quiet bt-btn-sm" onClick={report}>
              신고
            </button>
          )}
        </span>
      </div>
      {editing ? (
        <CommentEditor
          initial={comment.content}
          onCancel={() => setEditing(false)}
          onSubmit={async (content) => {
            try {
              const saved = await updateComment(comment.commentId, content)
              setEditing(false)
              onSaved(saved)
              showToast('댓글을 수정했습니다.')
            } catch (e) {
              if (e.code === 'NOT_FOUND') {
                showToast('이미 삭제된 댓글입니다.', 'error')
                onGone()
                return
              }
              throw e
            }
          }}
        />
      ) : (
        <p className="comment-content">{comment.content}</p>
      )}
      {confirming && (
        <ConfirmDialog
          title="댓글을 삭제할까요?"
          description="삭제한 댓글은 되돌릴 수 없습니다."
          confirmLabel="삭제하기"
          busy={busy}
          onConfirm={remove}
          onCancel={() => setConfirming(false)}
        />
      )}
    </li>
  )
}

/** 댓글 고치기 칸. onSubmit이 던지면 칸 아래에 문구를 보여 준다. */
function CommentEditor({ initial, onSubmit, onCancel }) {
  const [text, setText] = useState(initial)
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const errorId = useId()

  async function submit(event) {
    event.preventDefault()
    if (submitting) return
    if (!text.trim()) {
      setError('댓글 내용을 입력해 주세요.')
      return
    }
    setSubmitting(true)
    setError('')
    try {
      await onSubmit(text)
    } catch (e) {
      setError(messageOf(e))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <form className="comment-form" onSubmit={submit} noValidate>
      <textarea
        className="bt-input comment-input"
        aria-label="댓글 수정"
        aria-invalid={error ? 'true' : undefined}
        aria-describedby={error ? errorId : undefined}
        maxLength={MAX}
        rows={3}
        value={text}
        onChange={(e) => setText(e.target.value)}
        autoFocus
      />
      {error && (
        <p id={errorId} className="bt-help bt-help-error" role="alert">
          {error}
        </p>
      )}
      <div className="comment-form-foot">
        <span className="comment-length">
          {text.length}/{MAX}
        </span>
        <button type="button" className="bt-btn bt-btn-sm" onClick={onCancel} disabled={submitting}>
          취소
        </button>
        <button type="submit" className="bt-btn bt-btn-primary bt-btn-sm" disabled={submitting}>
          저장
        </button>
      </div>
    </form>
  )
}

/** 새 댓글. 비회원은 입력창을 누르는 순간 로그인 안내를 받는다(작성 전에 안내, prd.md 3장). */
function CommentForm({ postId, onCreated }) {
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
      setError('댓글 내용을 입력해 주세요.')
      return
    }
    setSubmitting(true)
    setError('')
    try {
      const created = await createComment(postId, text)
      setText('')
      onCreated(created)
      showToast('댓글을 등록했습니다.')
    } catch (e) {
      setError(e.code === 'NOT_FOUND' ? '삭제된 글에는 댓글을 쓸 수 없습니다.' : messageOf(e))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <form className="comment-form" onSubmit={submit} noValidate>
      <textarea
        className="bt-input comment-input"
        aria-label="댓글 내용"
        aria-invalid={error ? 'true' : undefined}
        aria-describedby={error ? errorId : undefined}
        placeholder={isMember ? '댓글을 입력해 주세요' : WRITE_LOGIN}
        maxLength={MAX}
        rows={3}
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
      <div className="comment-form-foot">
        {isMember && (
          <span className="comment-length">
            {text.length}/{MAX}
          </span>
        )}
        <button type="submit" className="bt-btn bt-btn-primary bt-btn-sm" disabled={submitting}>
          댓글 등록
        </button>
      </div>
    </form>
  )
}
