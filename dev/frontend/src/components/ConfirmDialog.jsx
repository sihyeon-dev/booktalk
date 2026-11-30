import { useEffect, useId, useRef } from 'react'

/**
 * 되돌릴 수 없는 동작(삭제)을 한 번 더 묻는 팝업. 디자인 시스템 Modal 모양에 브라우저 <dialog>를 써서
 * 포커스 가두기·Esc 닫기를 맡긴다. 처음 포커스는 "취소"다. 열려 있을 때만 그린다.
 */
export function ConfirmDialog({ title, description, confirmLabel, busy, onConfirm, onCancel }) {
  const ref = useRef(null)
  const titleId = useId()

  useEffect(() => {
    const dialog = ref.current
    dialog.showModal()
    return () => dialog.close()
  }, [])

  return (
    <dialog
      ref={ref}
      className="bt-modal confirm-dialog"
      aria-labelledby={titleId}
      onCancel={(event) => {
        event.preventDefault() // 닫기는 부모가 이 컴포넌트를 없애서 한다.
        if (!busy) onCancel()
      }}
    >
      <div className="bt-modal-head">
        <h2 id={titleId} className="bt-modal-title">
          {title}
        </h2>
      </div>
      <div className="bt-modal-body">
        <p className="confirm-dialog-text">{description}</p>
      </div>
      <div className="bt-modal-foot">
        <button type="button" className="bt-btn" onClick={onCancel} disabled={busy}>
          취소
        </button>
        <button type="button" className="bt-btn bt-btn-danger" onClick={onConfirm} disabled={busy}>
          {confirmLabel}
        </button>
      </div>
    </dialog>
  )
}
