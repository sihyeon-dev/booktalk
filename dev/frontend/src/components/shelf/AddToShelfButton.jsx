import { BookPlus } from 'lucide-react'
import { useState } from 'react'
import { useAuth } from '../../auth/authContext'
import { useToast } from '../toastContext'
import { AddBookModal } from './AddBookModal'

/**
 * 책 상세(W-04)의 "내 서재에 담기". 비회원이면 그 자리에서 로그인 안내(prd.md 3장 1번),
 * 회원이면 책 추가 팝업을 이 책으로 연다. 이미 담은 책이면 표시만 한다.
 *
 * @param onShelved 서재에 담겼으면(또는 이미 담겨 있으면) 불러 상세를 다시 맞춘다.
 */
export function AddToShelfButton({ book, onShelved }) {
  const { isMember, requireLogin } = useAuth()
  const { showToast } = useToast()
  const [open, setOpen] = useState(false)

  function openModal() {
    if (!isMember) {
      requireLogin('내 서재에 담으려면 로그인해 주세요.')
      return
    }
    setOpen(true)
  }

  return (
    <>
      {book.inMyShelf ? (
        <span className="bt-badge bt-badge-cloth">내 서재에 있음</span>
      ) : (
        <button type="button" className="bt-btn" onClick={openModal}>
          <BookPlus className="bt-icon" aria-hidden="true" />
          내 서재에 담기
        </button>
      )}
      {open && (
        <AddBookModal
          initialBook={book}
          onClose={() => setOpen(false)}
          onAdded={(_book, { coverError } = {}) => {
            setOpen(false)
            if (coverError) {
              showToast(`책은 기본 표지로 담았습니다. 표지를 올리지 못했습니다: ${coverError}`, 'error')
            } else {
              showToast('내 서재에 담았습니다.')
            }
            onShelved()
          }}
          onAlreadyAdded={onShelved}
        />
      )}
    </>
  )
}
