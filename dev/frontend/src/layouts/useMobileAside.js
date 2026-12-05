import { useId, useLayoutEffect, useRef, useState } from 'react'
import { useLocation } from 'react-router'

export function useMobileAside(loginPrompt, authVersion) {
  const id = useId()
  const toggleRef = useRef(null)
  const { key, pathname } = useLocation()
  const promptId = loginPrompt?.path === pathname ? loginPrompt.id : null
  // 새 화면이나 로그인 안내에는 이전 화면에서 수동으로 열고 닫은 상태를 적용하지 않는다.
  const scope = JSON.stringify([key, authVersion, promptId])
  const [override, setOverride] = useState(null)
  const manualOpen = override?.scope === scope ? override.open : undefined
  const open = manualOpen ?? (promptId !== null)

  // 로그인 안내가 열릴 때는 LoginPanel이 입력칸에 직접 초점을 준다.
  useLayoutEffect(() => {
    if (manualOpen && toggleRef.current?.offsetWidth) {
      document.getElementById(id)?.focus({ preventScroll: true })
    }
  }, [id, manualOpen, scope])

  function setOpen(next) {
    if (!next && toggleRef.current?.offsetWidth) toggleRef.current.focus()
    setOverride({ scope, open: next })
  }

  return { id, open, setOpen, toggleRef }
}
