import { useSearchParams } from 'react-router'
import { NoteList } from './NoteList'
import '../../styles/note.css'

/**
 * 내 서재의 "책장 / 독서 노트" 탭(prd.md 4.4·4.6). children은 책장 화면이고,
 * 독서 노트 탭은 모든 책의 내 노트를 최신순으로 모아 보여 준다.
 * 탭은 주소(?view=notes)에 남겨, 대화방 빠른 메모의 "노트 보기"에서 바로 이 탭으로 온다.
 */
export function ShelfTabs({ children }) {
  const [params, setParams] = useSearchParams()
  const notes = params.get('view') === 'notes'

  function select(next) {
    setParams(next ? { view: 'notes' } : {}, { replace: true })
  }

  return (
    <>
      <div className="bt-sort note-tabs" role="group" aria-label="내 서재 보기">
        <button type="button" aria-pressed={!notes} onClick={() => select(false)}>
          책장
        </button>
        <button type="button" aria-pressed={notes} onClick={() => select(true)}>
          독서 노트
        </button>
      </div>
      {notes ? (
        <section className="note-tab" aria-label="독서 노트">
          <NoteList showBook empty="아직 남긴 노트가 없습니다. 책장에서 책을 눌러 첫 노트를 남겨 보세요." />
        </section>
      ) : (
        children
      )}
    </>
  )
}
