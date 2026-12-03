import { ImageUp } from 'lucide-react'
import { useEffect, useState } from 'react'
import { fetchBook } from '../../api/books'
import { Modal } from '../Modal'
import { CoverChoices } from './CoverChoices'

const SOURCE_LABELS = { KAKAO: '검색 결과 표지', UPLOAD: '직접 올린 표지', NONE: '기본 표지' }

/**
 * 내 서재에서 이미 담은 책의 표지 바꾸기(W-11, prd.md 4.4). 책 패널(BookPanel) 아래에 붙는 작은 패널로,
 * 누르면 표지 고르기 팝업이 열린다. 책 패널은 독서 노트가 붙는 파일이라 고치지 않고 따로 둔다.
 *
 * @param onUpdate useMyShelf.updateBook (KAKAO·NONE으로 바꿀 때)
 * @param onUpload useMyShelf.uploadCover (이미지를 올릴 때)
 */
export function CoverEditor({ item, onUpdate, onUpload }) {
  const [open, setOpen] = useState(false)

  return (
    <section className="bt-panel shelf-cover-editor" aria-label="서재 표지">
      <span className="shelf-panel-meta">
        서재 표지: <b>{SOURCE_LABELS[item.coverSource]}</b>
      </span>
      <button type="button" className="bt-btn bt-btn-sm" onClick={() => setOpen(true)}>
        <ImageUp className="bt-icon" aria-hidden="true" />
        표지 바꾸기
      </button>
      {open && <CoverModal item={item} onUpdate={onUpdate} onUpload={onUpload} onClose={() => setOpen(false)} />}
    </section>
  )
}

export function CoverModal({ item, onUpdate, onUpload, onClose }) {
  const { book } = item
  const [value, setValue] = useState(item.coverSource)
  const [file, setFile] = useState(null)
  const [busy, setBusy] = useState(false)
  // 카카오 표지 주소는 서재 책 응답에 지금 표지일 때만 온다. 아니면 책 상세에서 판본 표지를 받아 온다.
  const [kakao, setKakao] = useState(() =>
    item.coverSource === 'KAKAO' ? { loaded: true, url: item.coverUrl } : { loaded: false, url: null },
  )

  useEffect(() => {
    if (kakao.loaded) return undefined
    const controller = new AbortController()
    fetchBook(book.isbn13, { signal: controller.signal })
      .then((detail) => setKakao({ loaded: true, url: detail.thumbnailUrl ?? null }))
      .catch(() => {
        if (!controller.signal.aborted) setKakao({ loaded: true, url: null })
      })
    return () => controller.abort()
  }, [book.isbn13, kakao.loaded])

  // 직접 올리기는 새 파일을 골랐을 때만 바뀐 것이다(지금 올려 둔 표지를 다시 고른 것은 그대로)
  const changed = value === 'UPLOAD' ? file != null : value !== item.coverSource

  async function save() {
    if (!changed || busy) return
    setBusy(true)
    const ok =
      value === 'UPLOAD'
        ? await onUpload(item.shelfBookId, file)
        : await onUpdate(item.shelfBookId, { coverSource: value }, `${SOURCE_LABELS[value]}로 바꿨습니다.`)
    setBusy(false)
    if (ok) onClose()
  }

  return (
    <Modal
      title="표지 바꾸기"
      busy={busy}
      onClose={onClose}
      footer={
        <>
          <button type="button" className="bt-btn" disabled={busy} onClick={onClose}>
            취소
          </button>
          <button type="button" className="bt-btn bt-btn-primary" disabled={!changed || busy} onClick={save}>
            {busy ? '바꾸는 중' : '바꾸기'}
          </button>
        </>
      }
    >
      <fieldset className="shelf-fieldset">
        <legend className="bt-label">{book.title}의 서재 표지</legend>
        <CoverChoices
          isbn13={book.isbn13}
          title={book.title}
          kakaoUrl={kakao.url}
          uploadedUrl={item.coverSource === 'UPLOAD' ? item.coverUrl : null}
          value={value}
          file={file}
          disabled={busy}
          onChange={(nextValue, nextFile) => {
            setValue(nextValue)
            setFile(nextFile)
          }}
        />
        <p className="bt-help">바꾸면 이전에 올린 이미지는 지워집니다. 다른 사람이 내 서재를 볼 때도 이 표지가 보입니다.</p>
      </fieldset>
    </Modal>
  )
}
