import { CircleAlert, Check } from 'lucide-react'
import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { ToastContext } from './toastContext'

const SHOW_MS = 3000

/** 화면 아래 가운데에 잠깐 뜨는 한 줄 안내. 3초 뒤 사라지고 마우스를 올리면 멈춘다(디자인 시스템 Toast). */
export function ToastProvider({ children }) {
  const [toast, setToast] = useState(null)
  const timer = useRef(null)
  const seq = useRef(0)

  const stopTimer = () => clearTimeout(timer.current)
  const startTimer = useCallback(() => {
    clearTimeout(timer.current)
    timer.current = setTimeout(() => setToast(null), SHOW_MS)
  }, [])

  const showToast = useCallback(
    (message, type = 'done') => {
      seq.current += 1
      setToast({ id: seq.current, message, type })
      startTimer()
    },
    [startTimer],
  )

  useEffect(() => () => clearTimeout(timer.current), [])

  const value = useMemo(() => ({ showToast }), [showToast])
  const isError = toast?.type === 'error'

  return (
    <ToastContext.Provider value={value}>
      {children}
      {toast && (
        <div className="app-toast" onMouseEnter={stopTimer} onMouseLeave={startTimer}>
          <div
            key={toast.id}
            className={`bt-toast bt-fade-in${isError ? ' bt-toast-error' : ''}`}
            role={isError ? 'alert' : 'status'}
          >
            {isError ? (
              <CircleAlert className="bt-icon" aria-hidden="true" />
            ) : (
              <Check className="bt-icon" aria-hidden="true" />
            )}
            {toast.message}
          </div>
        </div>
      )}
    </ToastContext.Provider>
  )
}
