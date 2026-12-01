import { useState } from 'react'
import { Link } from 'react-router'
import { createNote } from '../../api/notes'
import { useToast } from '../toastContext'
import { NoteForm } from './NoteForm'
import '../../styles/note.css'

/**
 * 대화방 빠른 메모(prd.md 4.3): 대화 중 떠오른 생각을 이 방의 책 독서 노트로 저장한다.
 * 저장하면 폼을 비우고, 내 서재의 독서 노트 탭에서 출처 방과 함께 보인다.
 */
export function QuickMemo({ roomId, workId }) {
  const { showToast } = useToast()
  const [formKey, setFormKey] = useState(0)

  async function save(body) {
    try {
      await createNote({ workId, sourceRoomId: roomId, quote: body.quote, thought: body.thought })
    } catch (e) {
      if (!e.errors?.length) showToast(e.message, 'error')
      throw e
    }
    setFormKey((k) => k + 1)
    showToast('독서 노트에 저장했습니다.')
  }

  return (
    <section className="bt-panel note-quick" aria-label="빠른 메모">
      <h2 className="bt-panel-title">빠른 메모</h2>
      <NoteForm key={formKey} showPage={false} submitLabel="노트에 저장" onSubmit={save} />
      <Link className="note-quick-link" to="/shelf?view=notes">
        내 서재에서 노트 보기
      </Link>
    </section>
  )
}
