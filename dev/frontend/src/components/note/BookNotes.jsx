import { Plus } from 'lucide-react'
import { useState } from 'react'
import { createNote } from '../../api/notes'
import { useToast } from '../toastContext'
import { NoteForm } from './NoteForm'
import { NoteList } from './NoteList'
import '../../styles/note.css'

/** 책 패널의 독서 노트(prd.md 4.6): 이 책의 내 노트 목록과 쓰기. 노트는 작품 단위라 판본을 바꿔도 이어진다. */
export function BookNotes({ workId }) {
  const { showToast } = useToast()
  const [writing, setWriting] = useState(false)
  const [listKey, setListKey] = useState(0)

  async function save(body) {
    try {
      await createNote({ workId, ...body })
    } catch (e) {
      if (!e.errors?.length) showToast(e.message, 'error')
      throw e
    }
    setWriting(false)
    setListKey((k) => k + 1)
    showToast('독서 노트를 남겼습니다.')
  }

  return (
    <div className="shelf-panel-section note-section">
      <div className="note-section-head">
        <h3 className="bt-label">독서 노트</h3>
        {!writing && (
          <button type="button" className="bt-btn bt-btn-sm" onClick={() => setWriting(true)}>
            <Plus className="bt-icon" aria-hidden="true" />
            노트 쓰기
          </button>
        )}
      </div>
      {writing && <NoteForm submitLabel="남기기" onSubmit={save} onCancel={() => setWriting(false)} />}
      <NoteList key={listKey} workId={workId} size={10} empty="아직 이 책의 노트가 없습니다." />
    </div>
  )
}
