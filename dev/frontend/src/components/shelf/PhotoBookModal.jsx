import { Camera, ImagePlus } from 'lucide-react'
import { useEffect, useEffectEvent, useId, useRef, useState } from 'react'
import { addPhotoShelfBook } from '../../api/shelves'
import { Modal } from '../Modal'
import { imageFromClipboard, isImageFile, toCoverFile } from './photoFile'
import { READ_STATUSES } from './shelfFormat'
import '../../styles/shelf.css'

const TITLE_MAX = 200
const UNREADABLE = '이 사진은 읽을 수 없습니다. jpg·png·webp 사진이나 스크린샷을 올려 주세요.'
const AUTHOR_MAX = 100

/**
 * 책 등록 팝업 (shelf-3d.md 5.2 B안): 표지 사진·스크린샷과 직접 쓴 제목(저자는 선택)만으로 서재에 책을 넣는다.
 * 사진은 파일 고르기, 끌어 놓기, Ctrl+V 붙여 넣기, 휴대폰 카메라로 넣는다. 고른 사진은 표지 비율로 잘라 미리 보여 준다.
 * 이렇게 담은 책은 그 회원의 서재에서만 쓰는 책이라 책 상세·대화방과는 이어지지 않는다.
 *
 * @param initialFile 방에서 Ctrl+V로 붙여 넣어 열었을 때의 이미지
 * @param onAdded (서재 책) 담은 책. 팝업을 닫는 것은 부르는 쪽이 한다
 */
export function PhotoBookModal({ initialFile = null, onClose, onAdded }) {
  const [cover, setCover] = useState(null) // { file, url }
  const [preparing, setPreparing] = useState(Boolean(initialFile))
  const [title, setTitle] = useState('')
  const [author, setAuthor] = useState('')
  const [readStatus, setReadStatus] = useState('BEFORE')
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState(null)
  const [dragging, setDragging] = useState(false)
  const fileRef = useRef(null)
  const cameraRef = useRef(null)
  const formId = useId()
  const titleId = useId()
  const authorId = useId()

  function pick(file) {
    if (!isImageFile(file)) {
      setError('이미지 파일만 올릴 수 있습니다.')
      return
    }
    setError(null)
    setPreparing(true)
    toCoverFile(file)
      .then((converted) => setCover({ file: converted, url: URL.createObjectURL(converted) }))
      .catch(() => setError(UNREADABLE))
      .finally(() => setPreparing(false))
  }

  // 방에서 Ctrl+V로 붙여 넣어 열었으면 그 사진부터 표지로 맞춘다
  useEffect(() => {
    if (!initialFile) return
    let alive = true
    toCoverFile(initialFile)
      .then((converted) => alive && setCover({ file: converted, url: URL.createObjectURL(converted) }))
      .catch(() => alive && setError(UNREADABLE))
      .finally(() => alive && setPreparing(false))
    return () => {
      alive = false
    }
  }, [initialFile])

  // 팝업이 열려 있는 동안 Ctrl+V로 붙여 넣은 이미지도 표지로 쓴다(글자 칸에 글을 붙이는 것은 그대로)
  const pickPasted = useEffectEvent((file) => pick(file))
  useEffect(() => {
    function onPaste(event) {
      const image = imageFromClipboard(event)
      if (!image) return
      event.preventDefault()
      pickPasted(image)
    }
    document.addEventListener('paste', onPaste)
    return () => document.removeEventListener('paste', onPaste)
  }, [])

  useEffect(() => () => cover && URL.revokeObjectURL(cover.url), [cover])

  async function submit(event) {
    event.preventDefault()
    if (submitting || preparing) return
    if (!cover) {
      setError('표지 사진을 올려 주세요.')
      return
    }
    if (!title.trim()) {
      setError('책 제목을 써 주세요.')
      return
    }
    setSubmitting(true)
    setError(null)
    try {
      const added = await addPhotoShelfBook({ file: cover.file, title: title.trim(), author: author.trim(), readStatus })
      setSubmitting(false)
      onAdded(added)
    } catch (e) {
      setSubmitting(false)
      setError(e.message)
    }
  }

  const footer = (
    <>
      <button type="button" className="bt-btn" disabled={submitting} onClick={onClose}>
        취소
      </button>
      <button type="submit" form={formId} className="bt-btn bt-btn-primary" disabled={submitting || preparing}>
        {submitting ? '넣는 중' : '서재에 넣기'}
      </button>
    </>
  )

  return (
    <Modal title="책 등록" onClose={onClose} busy={submitting} footer={footer}>
      <form id={formId} className="photo-book" onSubmit={submit}>
        <div
          className={`photo-book-drop${dragging ? ' is-dragging' : ''}${cover ? ' has-cover' : ''}`}
          onDragOver={(e) => {
            e.preventDefault()
            setDragging(true)
          }}
          onDragLeave={() => setDragging(false)}
          onDrop={(e) => {
            e.preventDefault()
            setDragging(false)
            pick(e.dataTransfer.files[0])
          }}
        >
          {cover ? (
            <img className="photo-book-preview" src={cover.url} alt="표지로 입힐 사진 미리 보기" />
          ) : (
            <div className="photo-book-empty" aria-hidden="true">
              <ImagePlus className="photo-book-icon" />
            </div>
          )}
          <div className="photo-book-pick">
            <p className="bt-help">
              {preparing
                ? '사진을 표지 크기로 맞추는 중'
                : cover
                  ? '이 사진이 책 표지로 입혀집니다.'
                  : '책 표지 사진이나 스크린샷을 올려 주세요. 끌어 놓거나 Ctrl+V로 붙여 넣어도 됩니다.'}
            </p>
            <div className="bt-row">
              <button type="button" className="bt-btn bt-btn-sm" disabled={submitting} onClick={() => fileRef.current.click()}>
                <ImagePlus className="bt-icon" aria-hidden="true" />
                {cover ? '다른 사진' : '사진 고르기'}
              </button>
              <button type="button" className="bt-btn bt-btn-sm photo-book-camera" disabled={submitting} onClick={() => cameraRef.current.click()}>
                <Camera className="bt-icon" aria-hidden="true" />
                찍기
              </button>
            </div>
            <input
              ref={fileRef}
              type="file"
              accept="image/*"
              hidden
              onChange={(e) => {
                pick(e.target.files[0])
                e.target.value = ''
              }}
            />
            <input
              ref={cameraRef}
              type="file"
              accept="image/*"
              capture="environment"
              hidden
              onChange={(e) => {
                pick(e.target.files[0])
                e.target.value = ''
              }}
            />
          </div>
        </div>

        <label className="bt-label" htmlFor={titleId}>
          제목
        </label>
        <input
          id={titleId}
          className="bt-input"
          value={title}
          maxLength={TITLE_MAX}
          required
          placeholder="책등과 표지에 쓰일 제목"
          disabled={submitting}
          onChange={(e) => setTitle(e.target.value)}
        />
        <label className="bt-label" htmlFor={authorId}>
          저자 <span className="bt-muted">(선택)</span>
        </label>
        <input
          id={authorId}
          className="bt-input"
          value={author}
          maxLength={AUTHOR_MAX}
          disabled={submitting}
          onChange={(e) => setAuthor(e.target.value)}
        />

        <fieldset className="shelf-fieldset">
          <legend className="bt-label">읽기 상태</legend>
          <div className="bt-sort">
            {READ_STATUSES.map((s) => (
              <button key={s.value} type="button" aria-pressed={readStatus === s.value} onClick={() => setReadStatus(s.value)}>
                {s.label}
              </button>
            ))}
          </div>
          {readStatus === 'DONE' && <p className="bt-help">완독 1회가 오늘 날짜로 기록됩니다.</p>}
        </fieldset>

        <p className="bt-help">사진으로 등록한 책은 내 서재에서만 쓰는 책이라 책 상세·대화방과는 이어지지 않습니다.</p>
        {error && (
          <p className="bt-help bt-help-error" role="alert">
            {error}
          </p>
        )}
      </form>
    </Modal>
  )
}
