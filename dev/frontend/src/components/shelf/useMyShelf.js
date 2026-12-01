import { useCallback, useEffect, useRef, useState } from 'react'
import * as shelfApi from '../../api/shelves'
import { useToast } from '../toastContext'
import { hasUnlockNews } from './decorView'
import { moveBook } from './shelfFormat'

/**
 * 내 서재의 정보·책 목록과 바꾸는 동작(W-11). 화면은 이 값만 그린다.
 * 바꾸는 동작은 서버가 받아들인 뒤에 목록에 반영한다. 순서 바꾸기만 먼저 옮겨 보여 주고, 실패하면 다시 불러온다.
 * 완독(완독 버튼, DONE으로 바꾸기, DONE으로 담기) 응답의 unlocked에 단계 상승·새 아이템이 있으면 unlocked에 담아
 * 화면이 알림을 띄우게 하고, decorSeq를 올려 아이템 목록을 다시 받게 한다(책 패널은 고치지 않고 여기서 응답을 본다).
 */
export function useMyShelf() {
  const { showToast } = useToast()
  const [reloadSeq, setReloadSeq] = useState(0)
  const [state, setState] = useState({ seq: -1, shelf: null, books: [], error: null })
  const [savingOrder, setSavingOrder] = useState(false)
  const [unlocked, setUnlocked] = useState(null)
  const [decorSeq, setDecorSeq] = useState(0)
  const savingOrderRef = useRef(false)

  useEffect(() => {
    const controller = new AbortController()
    const options = { signal: controller.signal }
    Promise.all([shelfApi.fetchMyShelf(options), shelfApi.fetchMyShelfBooks(options)])
      .then(([shelf, books]) => setState({ seq: reloadSeq, shelf, books, error: null }))
      .catch((error) => {
        if (!controller.signal.aborted) setState({ seq: reloadSeq, shelf: null, books: [], error })
      })
    return () => controller.abort()
  }, [reloadSeq])

  /** 처음 불러오기에 실패했을 때 "다시 시도" */
  const retry = useCallback(() => setReloadSeq((n) => n + 1), [])

  /** 화면을 비우지 않고 서버 값으로 맞춘다(다른 창에서 바뀐 경우). 실패하면 지금 화면을 둔다. */
  const refresh = useCallback(() => {
    Promise.all([shelfApi.fetchMyShelf(), shelfApi.fetchMyShelfBooks()])
      .then(([shelf, books]) => setState((s) => ({ ...s, shelf, books, error: null })))
      .catch(() => {})
  }, [])

  /** 책이 바뀌면 요약 통계만 다시 받는다. */
  const refreshStats = useCallback(() => {
    shelfApi
      .fetchMyShelf()
      .then((shelf) => setState((s) => ({ ...s, shelf })))
      .catch(() => {})
  }, [])

  /** 공개 설정 바꾸기(api-spec.md 5.1). 성공하면 서버가 돌려준 서재 정보로 바꾼다. 실패는 부르는 쪽이 알린다. */
  const changeVisibility = useCallback(async (isPublic) => {
    const shelf = await shelfApi.updateMyShelf({ isPublic })
    setState((s) => ({ ...s, shelf }))
    return shelf
  }, [])

  /** 완독 응답의 unlocked를 본다. 알릴 것이 있을 때만 알림·아이템 다시 받기 */
  const noticeUnlocked = useCallback((result) => {
    if (!hasUnlockNews(result)) return
    setUnlocked(result)
    setDecorSeq((n) => n + 1)
  }, [])

  const dismissUnlocked = useCallback(() => setUnlocked(null), [])

  const replaceBook = useCallback((book) => {
    setState((s) => ({ ...s, books: s.books.map((b) => (b.shelfBookId === book.shelfBookId ? book : b)) }))
  }, [])

  const handleError = useCallback(
    (error) => {
      // 401은 api 클라이언트가 로그인 상태에 알려 홈으로 보낸다.
      if (error.status === 401) return
      if (error.code === 'NOT_FOUND') {
        showToast('이미 서재에서 뺀 책입니다.', 'error')
        refresh()
        return
      }
      showToast(error.message, 'error')
    },
    [refresh, showToast],
  )

  /** 담기 팝업이 담은 책을 맨 끝에 붙인다. */
  const appendBook = useCallback(
    (book) => {
      setState((s) => ({
        ...s,
        books: [...s.books.filter((b) => b.shelfBookId !== book.shelfBookId), book],
      }))
      refreshStats()
      noticeUnlocked(book.unlocked)
    },
    [noticeUnlocked, refreshStats],
  )

  /** @returns {Promise<boolean>} 성공 여부 */
  const updateBook = useCallback(
    async (shelfBookId, changes, doneMessage) => {
      try {
        const book = await shelfApi.updateShelfBook(shelfBookId, changes)
        replaceBook(book)
        refreshStats()
        if (doneMessage) showToast(doneMessage)
        noticeUnlocked(book.unlocked)
        return true
      } catch (e) {
        handleError(e)
        return false
      }
    },
    [handleError, noticeUnlocked, refreshStats, replaceBook, showToast],
  )

  /** 표지 이미지 올리기(api-spec.md 5.1). 실패 문구는 토스트로 알린다. @returns {Promise<boolean>} 성공 여부 */
  const uploadCover = useCallback(
    async (shelfBookId, file) => {
      try {
        const book = await shelfApi.uploadShelfCover(shelfBookId, file)
        replaceBook(book)
        showToast('표지를 바꿨습니다.')
        return true
      } catch (e) {
        handleError(e)
        return false
      }
    },
    [handleError, replaceBook, showToast],
  )

  const finishBook = useCallback(
    async (shelfBookId) => {
      try {
        const { shelfBook, unlocked: result } = await shelfApi.finishShelfBook(shelfBookId)
        replaceBook(shelfBook)
        refreshStats()
        showToast(`완독을 기록했습니다. (${shelfBook.readCount}회)`)
        noticeUnlocked(result)
      } catch (e) {
        handleError(e)
      }
    },
    [handleError, noticeUnlocked, refreshStats, replaceBook, showToast],
  )

  /** @returns {Promise<boolean>} 성공 여부 */
  const removeBook = useCallback(
    async (shelfBookId) => {
      try {
        await shelfApi.removeShelfBook(shelfBookId)
        setState((s) => ({ ...s, books: s.books.filter((b) => b.shelfBookId !== shelfBookId) }))
        refreshStats()
        showToast('서재에서 뺐습니다.')
        return true
      } catch (e) {
        handleError(e)
        return false
      }
    },
    [handleError, refreshStats, showToast],
  )

  /** 순서 요청이 겹치면 서버에 남는 순서가 화면과 달라질 수 있어, 저장하는 동안에는 더 옮기지 않는다. */
  const { books } = state
  const reorder = useCallback(
    async (shelfBookId, insertAt) => {
      if (savingOrderRef.current) return
      const next = moveBook(books, shelfBookId, insertAt)
      if (!next) return
      savingOrderRef.current = true
      setSavingOrder(true)
      const ordered = next.map((b, i) => ({ ...b, sortOrder: i + 1 }))
      setState((s) => ({ ...s, books: ordered }))
      try {
        await shelfApi.saveShelfOrder(ordered.map((b) => b.shelfBookId))
      } catch (e) {
        if (e.status !== 401) {
          showToast(e.message, 'error')
          refresh()
        }
      } finally {
        savingOrderRef.current = false
        setSavingOrder(false)
      }
    },
    [books, refresh, showToast],
  )

  return {
    loading: state.seq !== reloadSeq,
    error: state.error,
    shelf: state.shelf,
    books,
    savingOrder,
    retry,
    refresh,
    appendBook,
    updateBook,
    uploadCover,
    finishBook,
    removeBook,
    reorder,
    changeVisibility,
    unlocked,
    dismissUnlocked,
    decorSeq,
  }
}
