import { useId, useState } from 'react'
import { createReport } from '../../api/reports'
import { Modal } from '../Modal'
import { useToast } from '../toastContext'

// 신고 사유 (prd.md 4.8, api-spec.md 8장). 서버 값과 화면 문구
const REPORT_REASONS = [
  { value: 'SPAM', label: '스팸·광고' },
  { value: 'ABUSE', label: '욕설·비하·혐오' },
  { value: 'OBSCENE', label: '음란·부적절한 내용' },
  { value: 'OFF_TOPIC', label: '책과 관계없는 내용' },
  { value: 'ETC', label: '기타' },
]
const DETAIL_MAX = 500
const TYPE_LABELS = { ROOM: '대화방', POST: '게시글', COMMENT: '댓글' }

/**
 * 신고 팝업 W-07 (prd.md 4.8). 신고 대상을 위에 보여 주고 사유 하나를 고른다(기타면 내용 필수).
 * 접수되면 닫고 "신고가 접수되었습니다"를 띄운다. 이미 신고한 대상(409)도 닫고 안내만 한다.
 * 대상이 그새 지워졌으면(404) 닫고 오류 안내를 띄운다.
 */
export function ReportModal({ targetType, targetId, targetLabel, onClose }) {
  const { showToast } = useToast()
  const [reason, setReason] = useState('')
  const [detail, setDetail] = useState('')
  const [error, setError] = useState(null)
  const [saving, setSaving] = useState(false)
  const id = useId()

  async function submit(event) {
    event.preventDefault()
    if (saving) return
    if (!reason) {
      setError('신고 사유를 골라 주세요.')
      return
    }
    if (reason === 'ETC' && !detail.trim()) {
      setError('기타 사유는 신고 내용을 입력해 주세요.')
      return
    }
    setError(null)
    setSaving(true)
    try {
      await createReport({ targetType, targetId, reason, detail: detail.trim() || null })
      showToast('신고가 접수되었습니다.')
      onClose()
    } catch (e) {
      setSaving(false)
      if (e.code === 'ALREADY_REPORTED') {
        showToast('이미 신고한 대상입니다.', 'error')
        onClose()
      } else if (e.code === 'NOT_FOUND') {
        showToast('삭제되었거나 없는 대상입니다.', 'error')
        onClose()
      } else {
        setError(e.errors?.[0]?.message ?? e.message)
      }
    }
  }

  const footer = (
    <>
      <button type="button" className="bt-btn" onClick={onClose} disabled={saving}>
        취소
      </button>
      <button type="submit" form={`${id}-form`} className="bt-btn bt-btn-danger" disabled={saving}>
        {saving ? '접수하는 중' : '신고하기'}
      </button>
    </>
  )

  return (
    <Modal title="신고하기" onClose={onClose} busy={saving} footer={footer}>
      <div className="report-target">
        <span className="bt-muted">신고 대상 · {TYPE_LABELS[targetType]}</span>
        <b>{targetLabel}</b>
      </div>
      <form id={`${id}-form`} className="report-form" onSubmit={submit} noValidate>
        <fieldset className="report-reasons">
          <legend className="bt-label">신고 사유</legend>
          {REPORT_REASONS.map((r) => (
            <label key={r.value} className="report-reason">
              <input
                type="radio"
                name={`${id}-reason`}
                value={r.value}
                checked={reason === r.value}
                onChange={() => {
                  setReason(r.value)
                  setError(null)
                }}
              />
              {r.label}
            </label>
          ))}
        </fieldset>
        <div className="report-detail">
          <label className="bt-label" htmlFor={`${id}-detail`}>
            신고 내용 {reason === 'ETC' ? '(필수)' : '(선택)'}
          </label>
          <textarea
            id={`${id}-detail`}
            className="bt-input report-textarea"
            rows={3}
            maxLength={DETAIL_MAX}
            placeholder="어떤 점이 문제인지 적어 주세요"
            value={detail}
            onChange={(e) => {
              setDetail(e.target.value)
              setError(null)
            }}
          />
          <p className="bt-help">
            {detail.trim().length}/{DETAIL_MAX}자
          </p>
        </div>
        {error && (
          <p className="bt-help bt-help-error" role="alert">
            {error}
          </p>
        )}
      </form>
    </Modal>
  )
}
