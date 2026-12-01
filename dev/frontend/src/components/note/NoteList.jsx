import { useCallback } from 'react'
import { listNotes } from '../../api/notes'
import { useSliceList } from '../../chat/useSliceList'
import { NoteItem } from './NoteItem'

/**
 * 내 노트 목록(최신순). workId가 있으면 그 책만(책 패널), 없으면 전체(독서 노트 탭).
 * 목록을 다시 불러오려면 부모가 key를 바꾼다(새 노트를 쓴 뒤 등).
 */
export function NoteList({ workId, size = 20, showBook = false, empty, onChanged }) {
  const fetchPage = useCallback((page, signal) => listNotes({ workId, page, size }, { signal }), [workId, size])
  const list = useSliceList(fetchPage)

  function changed() {
    list.reload()
    onChanged?.()
  }

  if (list.items.length === 0) {
    if (list.loading) return <p className="bt-muted note-state">불러오는 중</p>
    if (list.error) {
      return (
        <div className="note-state" role="alert">
          <p className="bt-muted">노트를 불러오지 못했습니다.</p>
          <button type="button" className="bt-btn bt-btn-sm" onClick={list.retry}>
            다시 시도
          </button>
        </div>
      )
    }
    return <p className="bt-muted note-state">{empty}</p>
  }

  return (
    <>
      <ul className="note-list">
        {list.items.map((note) => (
          <NoteItem key={note.noteId} note={note} showBook={showBook} onChanged={changed} />
        ))}
      </ul>
      {list.error && <p className="bt-help bt-help-error">{list.error.message}</p>}
      {list.hasNext && (
        <button
          type="button"
          className="bt-btn bt-btn-sm note-more"
          disabled={list.loading}
          onClick={list.error ? list.retry : list.loadMore}
        >
          {list.error ? '다시 시도' : '더 보기'}
        </button>
      )}
    </>
  )
}
