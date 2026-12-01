import { useCallback, useEffect, useState } from 'react'
import { fetchMyShelfItems, placeShelfItem } from '../../api/shelves'

/**
 * 내 서재 아이템 목록(잠긴 것 포함)과 놓기·옮기기·빼기(api-spec.md 5.1).
 * reloadKey가 바뀌면(완독으로 새 아이템이 열림) 다시 불러온다. 놓기는 서버가 받아들인 뒤 목록에 반영한다.
 */
export function useShelfItems(reloadKey) {
  const [state, setState] = useState({ key: null, items: [], error: null })

  useEffect(() => {
    const controller = new AbortController()
    fetchMyShelfItems({ signal: controller.signal })
      .then((items) => setState({ key: reloadKey, items, error: null }))
      .catch((error) => {
        if (!controller.signal.aborted) setState((s) => ({ ...s, key: reloadKey, error }))
      })
    return () => controller.abort()
  }, [reloadKey])

  /** slot이 null이면 보관함으로. 실패하면 오류를 던진다(부르는 쪽이 알림). */
  const place = useCallback(async (itemId, slot) => {
    const changed = await placeShelfItem(itemId, slot)
    setState((s) => ({ ...s, items: s.items.map((i) => (i.itemId === changed.itemId ? changed : i)) }))
    return changed
  }, [])

  const placedItems = state.items
    .filter((i) => i.slot)
    .map(({ itemId, code, name, slot }) => ({ itemId, code, name, slot }))

  return {
    loaded: state.key !== null,
    error: state.error,
    items: state.items,
    placedItems,
    place,
  }
}
