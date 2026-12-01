import { useCallback, useEffect, useState } from 'react'

/**
 * 관리자 표 하나의 불러오기 상태. fetcher(signal)가 바뀌면(조건·페이지 변경) 다시 부르고 이전 요청은 취소한다.
 * 결과에 어느 요청의 것인지(fetcher, version)를 함께 담아, 지금 요청의 결과가 아직 없으면 불러오는 중으로 본다
 * (effect 안에서 setLoading(true)를 바로 부르지 않기 위해). 표는 새 결과가 올 때까지 이전 결과를 그대로 보여 준다.
 * reload()는 처리·삭제 뒤 같은 조건으로 다시 부를 때 쓴다.
 */
export function useAdminList(fetcher) {
  const [version, setVersion] = useState(0)
  const [result, setResult] = useState({ fetcher: null, version: -1, data: null, error: null })

  useEffect(() => {
    const controller = new AbortController()
    fetcher(controller.signal)
      .then((data) => setResult({ fetcher, version, data, error: null }))
      .catch((error) => {
        if (!controller.signal.aborted) setResult((prev) => ({ ...prev, fetcher, version, error }))
      })
    return () => controller.abort()
  }, [fetcher, version])

  const reload = useCallback(() => setVersion((v) => v + 1), [])
  const loading = result.fetcher !== fetcher || result.version !== version
  return { data: result.data, error: loading ? null : result.error, loading, reload }
}
