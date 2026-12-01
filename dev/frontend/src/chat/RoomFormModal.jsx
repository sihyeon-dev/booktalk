import { X } from 'lucide-react'
import { useState } from 'react'
import { createRoom, updateRoom } from '../api/rooms'
import { BookCover } from '../components/BookCover'
import { spineColor } from '../components/bookFormat'
import { Modal } from '../components/Modal'
import {
  isComposingEnter,
  MEMBERS_DEFAULT,
  MEMBERS_MAX,
  MEMBERS_MIN,
  normalizeTag,
  TAGS_MAX,
  TITLE_MAX,
  validateMaxMembers,
  validateTitle,
} from './roomRules'

/**
 * 대화방 개설 팝업 W-05 (prd.md 4.3, api-spec.md 4.1)와 방장의 방 설정 팝업.
 * - 개설: book({ isbn13, title, authors, thumbnailUrl })을 위에 고정하고 "만들고 입장".
 * - 설정: room(대화방 카드)의 값으로 시작하고 "저장".
 * 입력 규칙은 서버와 같고(roomRules), 서버가 칸별 오류(errors[].field)를 주면 그 칸 아래에 보여 준다.
 * 성공하면 onDone(대화방 카드)를 부른다.
 */
export function RoomFormModal({ book, room, onClose, onDone }) {
  const editing = Boolean(room)
  const [title, setTitle] = useState(room?.title ?? '')
  const [tags, setTags] = useState(room?.tags ?? [])
  const [tagText, setTagText] = useState('')
  const [maxMembers, setMaxMembers] = useState(String(room?.maxMembers ?? MEMBERS_DEFAULT))
  const [errors, setErrors] = useState({})
  const [formError, setFormError] = useState(null)
  const [saving, setSaving] = useState(false)

  function addTag() {
    const { name, error } = normalizeTag(tagText, tags)
    setErrors((e) => ({ ...e, tags: error }))
    if (name) {
      setTags([...tags, name])
      setTagText('')
    }
  }

  function onTagKeyDown(event) {
    if (event.key !== 'Enter' || isComposingEnter(event)) return
    event.preventDefault() // 폼 제출 대신 태그 추가
    addTag()
  }

  async function submit(event) {
    event.preventDefault()
    // 입력칸에 남은 태그도 넣는다(Enter를 누르지 않고 바로 저장한 경우)
    let finalTags = tags
    if (tagText.trim()) {
      const { name, error } = normalizeTag(tagText, tags)
      if (error) {
        setErrors((e) => ({ ...e, tags: error }))
        return
      }
      finalTags = [...tags, name]
      setTags(finalTags)
      setTagText('')
    }
    const next = { title: validateTitle(title), maxMembers: validateMaxMembers(maxMembers), tags: null }
    setErrors(next)
    setFormError(null)
    if (next.title || next.maxMembers) return

    const body = { title: title.trim(), tags: finalTags, maxMembers: Number(maxMembers) }
    setSaving(true)
    try {
      const card = editing ? await updateRoom(room.roomId, body) : await createRoom({ isbn13: book.isbn13, ...body })
      onDone(card)
    } catch (e) {
      setSaving(false)
      showServerError(e)
    }
  }

  function showServerError(e) {
    if (e.code === 'INVALID_MAX_MEMBERS') {
      setErrors((prev) => ({ ...prev, maxMembers: e.message }))
      return
    }
    const fieldErrors = {}
    for (const { field, message } of e.errors ?? []) {
      const key = field.startsWith('tags') ? 'tags' : field
      if (['title', 'tags', 'maxMembers'].includes(key)) fieldErrors[key] ??= message
    }
    if (Object.keys(fieldErrors).length) {
      setErrors((prev) => ({ ...prev, ...fieldErrors }))
    } else {
      setFormError(e.message)
    }
  }

  const footer = (
    <>
      <button type="button" className="bt-btn" onClick={onClose} disabled={saving}>
        취소
      </button>
      <button type="submit" form="room-form" className="bt-btn bt-btn-primary" disabled={saving}>
        {saving ? '저장하는 중' : editing ? '저장' : '만들고 입장'}
      </button>
    </>
  )

  return (
    <Modal title={editing ? '방 설정' : '대화방 만들기'} onClose={onClose} busy={saving} footer={footer}>
      {book && (
        <div className="room-form-book">
          <span className={`bt-mat bt-mat-${spineColor(book.isbn13, book.title)} room-form-mat`}>
            <BookCover isbn13={book.isbn13} title={book.title} thumbnailUrl={book.thumbnailUrl} />
          </span>
          <span className="room-form-book-text">
            <b>{book.title}</b>
            {book.authors?.length > 0 && <span className="bt-muted">{book.authors.join(', ')}</span>}
          </span>
        </div>
      )}
      <form id="room-form" className="room-form" onSubmit={submit} noValidate>
        <Field id="room-title" label="방 제목" error={errors.title} help={`${title.trim().length}/${TITLE_MAX}자`}>
          <input
            id="room-title"
            className="bt-input"
            value={title}
            maxLength={TITLE_MAX + 10}
            placeholder="예: 어린 왕자 다시 읽는 사람"
            onChange={(e) => setTitle(e.target.value)}
          />
        </Field>
        <Field
          id="room-tag"
          label={`태그 (선택, 최대 ${TAGS_MAX}개)`}
          error={errors.tags}
          help="입력하고 Enter를 누르면 추가됩니다."
        >
          {tags.length > 0 && (
            <div className="bt-row" aria-label="넣은 태그">
              {tags.map((tag) => (
                <span key={tag} className="bt-tag">
                  #{tag}
                  <button
                    type="button"
                    className="bt-tag-remove"
                    aria-label={`${tag} 태그 빼기`}
                    onClick={() => setTags(tags.filter((t) => t !== tag))}
                  >
                    <X className="bt-icon" aria-hidden="true" />
                  </button>
                </span>
              ))}
            </div>
          )}
          <input
            id="room-tag"
            className="bt-input"
            value={tagText}
            disabled={tags.length >= TAGS_MAX}
            placeholder={tags.length >= TAGS_MAX ? '태그를 모두 넣었습니다' : '예: 재독'}
            onChange={(e) => setTagText(e.target.value)}
            onKeyDown={onTagKeyDown}
          />
        </Field>
        <Field id="room-max" label="최대 인원" error={errors.maxMembers} help={`${MEMBERS_MIN}~${MEMBERS_MAX}명`}>
          <input
            id="room-max"
            className="bt-input room-form-number"
            type="number"
            inputMode="numeric"
            min={MEMBERS_MIN}
            max={MEMBERS_MAX}
            value={maxMembers}
            onChange={(e) => setMaxMembers(e.target.value)}
          />
        </Field>
        {formError && (
          <p className="bt-help bt-help-error" role="alert">
            {formError}
          </p>
        )}
      </form>
    </Modal>
  )
}

function Field({ id, label, error, help, children }) {
  const messageId = `${id}-message`
  return (
    <div className="bt-field">
      <label className="bt-label" htmlFor={id}>
        {label}
      </label>
      {children}
      <p id={messageId} className={`bt-help${error ? ' bt-help-error' : ''}`} role={error ? 'alert' : undefined}>
        {error ?? help}
      </p>
    </div>
  )
}
