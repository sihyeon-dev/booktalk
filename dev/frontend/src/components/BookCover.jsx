import { useState } from 'react'
import { spineColor } from './bookFormat'

/**
 * 표지: 카카오 표지(thumbnailUrl)가 있으면 그 이미지, 없거나 불러오지 못하면 기본 표지(제목 + 책등 색).
 * prd.md 4.2 "표지·소개가 비는 책은 기본 표지". size="lg"는 책 상세 머리(148×214).
 */
export function BookCover({ isbn13, title, thumbnailUrl, size }) {
  // 실패한 주소를 기억해 두면, 같은 컴포넌트에 다른 책이 들어와도 그 책의 이미지는 다시 시도한다.
  const [failedUrl, setFailedUrl] = useState(null)
  const sizeClass = size === 'lg' ? ' bt-cover-lg' : ''

  if (thumbnailUrl && failedUrl !== thumbnailUrl) {
    return (
      <span className={`bt-cover${sizeClass}`}>
        {/* 표지는 장식이 아니라 책을 알아보는 단서지만, 바로 옆에 제목이 있으므로 alt는 비운다 */}
        <img
          src={thumbnailUrl}
          alt=""
          loading="lazy"
          referrerPolicy="no-referrer"
          onError={() => setFailedUrl(thumbnailUrl)}
        />
      </span>
    )
  }

  return (
    <span className={`bt-cover bt-cover-default bt-c${spineColor(isbn13, title)}${sizeClass}`} aria-hidden="true">
      {title}
    </span>
  )
}
