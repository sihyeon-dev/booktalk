import { createContext, useContext } from 'react'

export const ToastContext = createContext(null)

/** showToast(문구, 'done' | 'error') — 한 번에 하나만 띄운다(디자인 시스템 Toast). */
export function useToast() {
  const value = useContext(ToastContext)
  if (!value) throw new Error('useToast는 ToastProvider 안에서만 쓸 수 있습니다.')
  return value
}
