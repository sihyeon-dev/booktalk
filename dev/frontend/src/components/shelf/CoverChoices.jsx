import { ImageUp } from 'lucide-react'
import { useEffect, useId, useRef, useState } from 'react'
import { BookCover } from '../BookCover'
import { COVER_ACCEPT, checkCoverFile } from './coverFile'

/**
 * 서재 표지 고르기(W-12 ②, prd.md 4.4): 검색 결과(카카오) 표지 / 직접 올리기 / 기본 표지.
 * 책 추가 팝업과 "표지 바꾸기" 팝업이 함께 쓴다. 고른 파일은 부모가 들고 있고, 이 부품은 미리보기만 만든다.
 *
 * @param kakaoUrl 판본의 카카오 표지(없으면 그 선택지를 숨김)
 * @param uploadedUrl 이미 올려 둔 표지(표지 바꾸기에서 새 파일을 고르기 전 미리보기)
 * @param value 'KAKAO' | 'UPLOAD' | 'NONE'
 * @param file 새로 고른 파일(없으면 null)
 * @param onChange (value, file) 선택이 바뀌면 부른다. 파일을 고르면 value는 UPLOAD
 */
export function CoverChoices({ isbn13, title, kakaoUrl, uploadedUrl, value, file, onChange, disabled }) {
  const inputRef = useRef(null)
  const helpId = useId()
  const [fileError, setFileError] = useState(null)
  const preview = useFilePreview(file)
  const uploadPreview = preview.url ?? uploadedUrl ?? null

  function pick(event) {
    const picked = event.target.files?.[0]
    event.target.value = '' // 같은 파일을 다시 골라도 change가 오게 비운다
    if (!picked) return
    const problem = checkCoverFile(picked)
    setFileError(problem)
    if (problem) return
    preview.show(picked)
    onChange('UPLOAD', picked)
  }

  /** 직접 올리기를 누르면: 미리볼 이미지가 있으면 그것을 고르고, 없으면 파일 고르기 창을 연다. */
  function chooseUpload() {
    if (uploadPreview) onChange('UPLOAD', file)
    else inputRef.current?.click()
  }

  return (
    <>
      <div className="shelf-covers">
        {kakaoUrl && (
          <CoverOption
            label="검색 결과 표지"
            checked={value === 'KAKAO'}
            disabled={disabled}
            onChange={() => onChange('KAKAO', file)}
          >
            <BookCover isbn13={isbn13} title={title} thumbnailUrl={kakaoUrl} />
          </CoverOption>
        )}
        <CoverOption label="직접 올리기" checked={value === 'UPLOAD'} disabled={disabled} onChange={chooseUpload}>
          {uploadPreview ? (
            <BookCover isbn13={isbn13} title={title} thumbnailUrl={uploadPreview} />
          ) : (
            <span className="bt-cover shelf-cover-empty" aria-hidden="true">
              <ImageUp className="bt-icon" />
            </span>
          )}
        </CoverOption>
        <CoverOption
          label="기본 표지"
          checked={value === 'NONE'}
          disabled={disabled}
          onChange={() => onChange('NONE', file)}
        >
          <BookCover isbn13={isbn13} title={title} thumbnailUrl={null} />
        </CoverOption>
      </div>
      <div className="shelf-cover-upload">
        <input
          ref={inputRef}
          type="file"
          accept={COVER_ACCEPT}
          hidden
          aria-label="표지 이미지 파일"
          aria-describedby={helpId}
          onChange={pick}
        />
        <button type="button" className="bt-btn bt-btn-sm" disabled={disabled} onClick={() => inputRef.current?.click()}>
          <ImageUp className="bt-icon" aria-hidden="true" />
          {uploadPreview ? '다른 이미지 고르기' : '이미지 고르기'}
        </button>
        <span id={helpId} className="bt-help">
          {file ? file.name : 'jpg·png·webp, 2MB 이하'}
        </span>
      </div>
      {fileError && (
        <p className="bt-help bt-help-error" role="alert">
          {fileError}
        </p>
      )}
    </>
  )
}

function CoverOption({ label, checked, disabled, onChange, children }) {
  return (
    <label className="shelf-cover-option">
      <input type="radio" name="cover" checked={checked} disabled={disabled} onChange={onChange} />
      {children}
      <span>{label}</span>
    </label>
  )
}

/**
 * 고른 파일의 미리보기 주소. 고를 때(이벤트) 만들고, 다른 파일을 고르거나 화면이 닫히면 풀어 메모리를 돌려준다.
 * 부모가 들고 있는 file과 같을 때만 주소를 돌려준다.
 */
function useFilePreview(file) {
  const [state, setState] = useState({ file: null, url: null })
  const urlRef = useRef(null)

  useEffect(() => () => urlRef.current && URL.revokeObjectURL(urlRef.current), [])

  function show(picked) {
    if (urlRef.current) URL.revokeObjectURL(urlRef.current)
    urlRef.current = URL.createObjectURL(picked)
    setState({ file: picked, url: urlRef.current })
  }

  return { url: file && state.file === file ? state.url : null, show }
}
