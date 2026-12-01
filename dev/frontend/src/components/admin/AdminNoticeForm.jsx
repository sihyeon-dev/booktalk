import { useId, useState } from 'react'
import { createNotice, updateNotice } from '../../api/admin'
import { Modal } from '../Modal'
import { FieldHelp } from '../mypage/FieldHelp'
import { DISPLAY_OPTIONS } from './adminFormat'

const TITLE_MAX = 100
const CONTENT_MAX = 10000

/**
 * 공지 작성·수정 팝업 (prd.md 4.8, api-spec.md 9장). notice가 있으면 수정, 없으면 작성.
 * 화면에서 먼저 빈칸만 막고, 글자 수·노출 위치 오류는 서버의 errors[].field로 칸 아래에 보여 준다.
 * 저장하면 onSaved(공지 상세)를 부른다.
 */
export function AdminNoticeForm({ notice, onSaved, onClose }) {
  const id = useId()
  const [title, setTitle] = useState(notice?.title ?? '')
  const [content, setContent] = useState(notice?.content ?? '')
  const [display, setDisplay] = useState(notice?.display ?? 'HOME')
  const [errors, setErrors] = useState({})
  const [busy, setBusy] = useState(false)

  const submit = async (event) => {
    event.preventDefault()
    const local = {}
    if (!title.trim()) local.title = '제목을 입력해 주세요.'
    if (!content.trim()) local.content = '내용을 입력해 주세요.'
    if (Object.keys(local).length > 0) {
      setErrors(local)
      return
    }
    setBusy(true)
    try {
      const body = { title, content, display }
      const saved = notice ? await updateNotice(notice.noticeId, body) : await createNotice(body)
      onSaved(saved)
    } catch (e) {
      const byField = {}
      for (const err of e.errors ?? []) byField[err.field] = err.message
      if (Object.keys(byField).length === 0) byField.form = e.message
      setErrors(byField)
      setBusy(false)
    }
  }

  const formId = `${id}-form`
  return (
    <Modal
      title={notice ? '공지 수정' : '공지 작성'}
      onClose={onClose}
      busy={busy}
      footer={
        <>
          <button type="button" className="bt-btn" onClick={onClose} disabled={busy}>
            취소
          </button>
          <button type="submit" form={formId} className="bt-btn bt-btn-primary" disabled={busy}>
            {busy ? '저장하는 중' : notice ? '수정' : '올리기'}
          </button>
        </>
      }
    >
      <form id={formId} className="admin-notice-form" onSubmit={submit} noValidate>
        <div className="bt-field">
          <label className="bt-label" htmlFor={`${id}-title`}>
            제목
          </label>
          <input
            id={`${id}-title`}
            className="bt-input"
            type="text"
            value={title}
            maxLength={TITLE_MAX}
            aria-invalid={errors.title ? 'true' : undefined}
            aria-describedby={`${id}-title-help`}
            onChange={(event) => {
              setTitle(event.target.value)
              setErrors((prev) => ({ ...prev, title: undefined }))
            }}
          />
          <FieldHelp id={`${id}-title-help`} error={errors.title} hint={`${TITLE_MAX}자 이하`} />
        </div>

        <div className="bt-field">
          <span className="bt-label" id={`${id}-display`}>
            노출 위치
          </span>
          <div className="bt-sort" role="group" aria-labelledby={`${id}-display`}>
            {DISPLAY_OPTIONS.map((option) => (
              <button
                key={option.value}
                type="button"
                aria-pressed={display === option.value}
                onClick={() => {
                  setDisplay(option.value)
                  setErrors((prev) => ({ ...prev, display: undefined }))
                }}
              >
                {option.label}
              </button>
            ))}
          </div>
          <FieldHelp
            id={`${id}-display-help`}
            error={errors.display}
            hint="홈은 홈 오른쪽 공지사항, 커뮤니티는 커뮤니티 공지 탭에 나옵니다."
          />
        </div>

        <div className="bt-field">
          <label className="bt-label" htmlFor={`${id}-content`}>
            내용
          </label>
          <textarea
            id={`${id}-content`}
            className="bt-input admin-notice-textarea"
            rows={8}
            value={content}
            maxLength={CONTENT_MAX}
            aria-invalid={errors.content ? 'true' : undefined}
            aria-describedby={`${id}-content-help`}
            onChange={(event) => {
              setContent(event.target.value)
              setErrors((prev) => ({ ...prev, content: undefined }))
            }}
          />
          <FieldHelp
            id={`${id}-content-help`}
            error={errors.content}
            hint={`${content.length.toLocaleString()} / ${CONTENT_MAX.toLocaleString()}자. 줄바꿈은 그대로 보입니다.`}
          />
        </div>

        {errors.form && (
          <p className="bt-help bt-help-error" role="alert">
            {errors.form}
          </p>
        )}
      </form>
    </Modal>
  )
}
