import { MessagesSquare, Pencil, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router'
import { deleteNote, updateNote } from '../../api/notes'
import { ConfirmDialog } from '../ConfirmDialog'
import { formatDate } from '../bookFormat'
import { useToast } from '../toastContext'
import { NoteForm } from './NoteForm'

/**
 * 노트 한 건: 보기 ↔ 고치기, 지우기(한 번 더 묻기). 바뀌면 onChanged()로 부모 목록을 다시 불러온다.
 * showBook이면 책 제목을 함께 보여 준다(독서 노트 탭처럼 여러 책이 섞인 목록).
 */
export function NoteItem({ note, showBook, onChanged }) {
  const { showToast } = useToast()
  const [editing, setEditing] = useState(false)
  const [confirming, setConfirming] = useState(false)
  const [deleting, setDeleting] = useState(false)

  async function save(body) {
    try {
      await updateNote(note.noteId, body)
    } catch (e) {
      if (!e.errors?.length) showToast(e.message, 'error')
      throw e
    }
    setEditing(false)
    showToast('노트를 고쳤습니다.')
    onChanged()
  }

  async function remove() {
    setDeleting(true)
    try {
      await deleteNote(note.noteId)
      setConfirming(false)
      showToast('노트를 지웠습니다.')
      onChanged()
    } catch (e) {
      showToast(e.message, 'error')
    } finally {
      setDeleting(false)
    }
  }

  if (editing) {
    return (
      <li className="note-item">
        <NoteForm initial={note} submitLabel="고치기" onSubmit={save} onCancel={() => setEditing(false)} />
      </li>
    )
  }

  return (
    <li className="note-item">
      {showBook && <p className="note-book">{note.book.title}</p>}
      {note.quote && <blockquote className="note-quote">{note.quote}</blockquote>}
      <p className="note-thought">{note.thought}</p>
      <div className="note-meta">
        <span>
          {note.page && `${note.page}쪽 · `}
          {formatDate(note.createdAt.slice(0, 10))}
        </span>
        {note.sourceRoom && (
          <Link className="note-source" to={`/rooms/${note.sourceRoom.roomId}`}>
            <MessagesSquare className="bt-icon" aria-hidden="true" />
            {note.sourceRoom.title}
          </Link>
        )}
        <span className="note-actions">
          <button type="button" className="bt-iconbtn" aria-label="노트 고치기" onClick={() => setEditing(true)}>
            <Pencil className="bt-icon" aria-hidden="true" />
          </button>
          <button type="button" className="bt-iconbtn" aria-label="노트 지우기" onClick={() => setConfirming(true)}>
            <Trash2 className="bt-icon" aria-hidden="true" />
          </button>
        </span>
      </div>
      {confirming && (
        <ConfirmDialog
          title="노트를 지울까요?"
          description="지운 노트는 되돌릴 수 없습니다."
          confirmLabel="지우기"
          busy={deleting}
          onConfirm={remove}
          onCancel={() => setConfirming(false)}
        />
      )}
    </li>
  )
}
