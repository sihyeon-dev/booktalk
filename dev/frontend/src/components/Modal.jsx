import { X } from 'lucide-react'
import { useEffect, useId, useRef } from 'react'
import { createPortal } from 'react-dom'

/**
 * 팝업(디자인 시스템 Modal). 화면 위 고정 덮개 + 가운데 상자. Esc·바깥 클릭·닫기 버튼으로 닫는다.
 * 열리면 첫 입력칸으로 초점을 옮기고, 닫히면 열기 전 초점으로 돌려준다.
 * busy인 동안(저장 중)은 닫지 않는다.
 */
export function Modal({ title, onClose, busy = false, children, footer }) {
  const titleId = useId()
  const boxRef = useRef(null)

  useEffect(() => {
    const previous = document.activeElement
    const first = boxRef.current?.querySelector('input, select, textarea, button:not(.modal-close)')
    first?.focus()
    return () => previous?.focus?.()
  }, [])

  useEffect(() => {
    function onKey(event) {
      if (event.key === 'Escape' && !busy) onClose()
    }
    document.addEventListener('keydown', onKey)
    return () => document.removeEventListener('keydown', onKey)
  }, [busy, onClose])

  return createPortal(
    <div
      className="app-modal"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget && !busy) onClose()
      }}
    >
      <div ref={boxRef} className="bt-modal bt-fade-in" role="dialog" aria-modal="true" aria-labelledby={titleId}>
        <div className="bt-modal-head">
          <h2 id={titleId} className="bt-modal-title">
            {title}
          </h2>
          <button
            type="button"
            className="bt-btn bt-btn-quiet bt-btn-sm modal-close"
            aria-label="닫기"
            onClick={onClose}
            disabled={busy}
          >
            <X className="bt-icon" aria-hidden="true" />
          </button>
        </div>
        <div className="bt-modal-body">{children}</div>
        {footer && <div className="bt-modal-foot">{footer}</div>}
      </div>
    </div>,
    document.body,
  )
}
