import { useId, useState } from 'react'

// 서버 입력 규칙과 같게 (api-spec.md 6장)
const NOTE_LIMITS = { page: 20, quote: 1000, thought: 10000 }

/**
 * 노트 쓰기·고치기 폼. onSubmit({ page, quote, thought })이 끝날 때까지 버튼을 막는다.
 * 실패하면 입력한 내용을 그대로 두고, 서버가 준 칸별 오류를 칸 아래에 보여 준다.
 * showPage가 false면 쪽수 칸을 숨긴다(대화방 빠른 메모).
 */
export function NoteForm({ initial, submitLabel, showPage = true, onSubmit, onCancel }) {
  const [values, setValues] = useState({
    page: initial?.page ?? '',
    quote: initial?.quote ?? '',
    thought: initial?.thought ?? '',
  })
  const [errors, setErrors] = useState({})
  const [busy, setBusy] = useState(false)
  const id = useId()

  function change(field, value) {
    setValues((prev) => ({ ...prev, [field]: value }))
    if (errors[field]) setErrors((prev) => ({ ...prev, [field]: undefined }))
  }

  async function submit(event) {
    event.preventDefault()
    if (busy) return
    if (!values.thought.trim()) {
      setErrors({ thought: '내 생각을 입력해 주세요.' })
      return
    }
    setBusy(true)
    try {
      await onSubmit({ page: values.page.trim(), quote: values.quote.trim(), thought: values.thought })
    } catch (e) {
      const fieldErrors = Object.fromEntries((e.errors ?? []).map((err) => [err.field, err.message]))
      setErrors(fieldErrors)
    } finally {
      setBusy(false)
    }
  }

  return (
    <form className="note-form" onSubmit={submit} noValidate>
      {showPage && (
        <Field id={`${id}-page`} label="쪽수" error={errors.page}>
          <input
            id={`${id}-page`}
            className="bt-input note-input-sm"
            maxLength={NOTE_LIMITS.page}
            placeholder="예: 12~15"
            value={values.page}
            aria-invalid={Boolean(errors.page)}
            onChange={(e) => change('page', e.target.value)}
          />
        </Field>
      )}
      <Field id={`${id}-quote`} label="구절" error={errors.quote}>
        <textarea
          id={`${id}-quote`}
          className="bt-input note-textarea"
          rows={2}
          maxLength={NOTE_LIMITS.quote}
          placeholder="마음에 남은 문장 (선택)"
          value={values.quote}
          aria-invalid={Boolean(errors.quote)}
          onChange={(e) => change('quote', e.target.value)}
        />
      </Field>
      <Field id={`${id}-thought`} label="내 생각" error={errors.thought}>
        <textarea
          id={`${id}-thought`}
          className="bt-input note-textarea"
          rows={3}
          maxLength={NOTE_LIMITS.thought}
          placeholder="읽으며 든 생각을 적어 보세요"
          value={values.thought}
          aria-invalid={Boolean(errors.thought)}
          onChange={(e) => change('thought', e.target.value)}
        />
      </Field>
      <div className="note-form-foot">
        {onCancel && (
          <button type="button" className="bt-btn bt-btn-sm" disabled={busy} onClick={onCancel}>
            취소
          </button>
        )}
        <button type="submit" className="bt-btn bt-btn-primary bt-btn-sm" disabled={busy}>
          {submitLabel}
        </button>
      </div>
    </form>
  )
}

function Field({ id, label, error, children }) {
  return (
    <div className="note-field">
      <label className="bt-label" htmlFor={id}>
        {label}
      </label>
      {children}
      {error && <p className="bt-help bt-help-error">{error}</p>}
    </div>
  )
}
