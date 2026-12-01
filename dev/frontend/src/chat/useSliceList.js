import { useCallback, useEffect, useRef, useState } from 'react'

/**
 * 무한 스크롤 목록(Slice, api-spec.md 1.3) 상태. fetchPage(page, signal) → { items, hasNext }.
 * 조건이 바뀌면 부르는 쪽이 key를 바꿔 새로 만든다(이전 조건의 목록·요청이 섞이지 않게).
 * 첫 페이지는 바로 부르고, 다음 페이지는 loadMore(맨 아래 표시가 보일 때·"더 보기")로 부른다.
 * 오류가 난 뒤에는 자동으로 다시 부르지 않고 retry를 기다린다.
 */
export function useSliceList(fetchPage) {
  const [items, setItems] = useState([])
  const [nextPage, setNextPage] = useState(0)
  const [hasNext, setHasNext] = useState(true)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const loadingRef = useRef(false)
  const abortRef = useRef(null)

  const run = useCallback(
    (page) => {
      loadingRef.current = true
      const controller = new AbortController()
      abortRef.current = controller
      fetchPage(page, controller.signal)
        .then((data) => {
          setItems((prev) => (page === 0 ? data.items : [...prev, ...data.items]))
          setHasNext(data.hasNext)
          setNextPage(page + 1)
        })
        .catch((e) => {
          if (!controller.signal.aborted) setError(e)
        })
        .finally(() => {
          if (abortRef.current === controller) {
            abortRef.current = null
            loadingRef.current = false
            setLoading(false)
          }
        })
    },
    [fetchPage],
  )

  useEffect(() => {
    run(0)
    return () => {
      abortRef.current?.abort()
      abortRef.current = null
      loadingRef.current = false
    }
  }, [run])

  const load = useCallback(
    (page) => {
      if (loadingRef.current) return
      setLoading(true)
      setError(null)
      run(page)
    },
    [run],
  )

  const loadMore = useCallback(() => load(nextPage), [load, nextPage])
  /** 목록을 처음부터 다시(나가기 뒤 등) */
  const reload = useCallback(() => load(0), [load])
  /** 오류 뒤 다시 시도: 받은 것이 없으면 첫 페이지, 있으면 다음 페이지 */
  const retry = useCallback(() => load(items.length === 0 ? 0 : nextPage), [load, items.length, nextPage])

  return { items, hasNext, loading, error, loadMore, reload, retry }
}

/** 메인 영역 맨 아래 표시(sentinel)가 보이면 onVisible. 오류·끝·불러오는 중에는 멈춘다. */
export function useBottomSentinel(sentinelRef, { enabled, onVisible }) {
  useEffect(() => {
    const sentinel = sentinelRef.current
    if (!sentinel || !enabled) return undefined
    const observer = new IntersectionObserver(
      (entries) => {
        if (entries[0].isIntersecting) onVisible()
      },
      { root: sentinel.closest('.app-main'), rootMargin: '0px 0px 240px 0px' },
    )
    observer.observe(sentinel)
    return () => observer.disconnect()
  }, [sentinelRef, enabled, onVisible])
}
