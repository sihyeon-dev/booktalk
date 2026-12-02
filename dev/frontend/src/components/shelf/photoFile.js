// 사진으로 책 등록(shelf-3d.md 5.2)에서 쓰는 사진 처리

/** 표지 비율 가로:세로 = 5:7, 올리는 그림 크기(픽셀). 서버 업로드 제한 2MB 안에 들도록 줄여 JPEG로 만든다 */
const COVER_W = 750
const COVER_H = 1050

/** 이미지 파일인지(스크린샷 붙여 넣기·카메라 포함). 형식은 브라우저가 읽을 수 있으면 되고, 올릴 때 JPEG로 바꾼다 */
export function isImageFile(file) {
  return Boolean(file) && file.type.startsWith('image/')
}

/** 클립보드에 이미지가 있으면 그 파일 */
export function imageFromClipboard(event) {
  for (const item of event.clipboardData?.items ?? []) {
    if (item.kind === 'file' && item.type.startsWith('image/')) return item.getAsFile()
  }
  return null
}

/**
 * 사진을 표지 비율(5:7)에 맞춰 가운데를 잘라 줄이고 JPEG 파일로 만든다(shelf-3d.md 5.2 흐름 3).
 * 큰 사진·PNG 스크린샷도 2MB 아래로 들어간다.
 */
export async function toCoverFile(file) {
  const bitmap = await createImageBitmap(file)
  const scale = Math.max(COVER_W / bitmap.width, COVER_H / bitmap.height)
  const sw = COVER_W / scale
  const sh = COVER_H / scale
  const canvas = document.createElement('canvas')
  canvas.width = COVER_W
  canvas.height = COVER_H
  const ctx = canvas.getContext('2d')
  ctx.fillStyle = '#fff'
  ctx.fillRect(0, 0, COVER_W, COVER_H)
  ctx.drawImage(bitmap, (bitmap.width - sw) / 2, (bitmap.height - sh) / 2, sw, sh, 0, 0, COVER_W, COVER_H)
  bitmap.close()
  const blob = await new Promise((resolve) => canvas.toBlob(resolve, 'image/jpeg', 0.86))
  if (!blob) throw new Error('사진을 표지로 바꾸지 못했습니다.')
  return new File([blob], 'cover.jpg', { type: 'image/jpeg' })
}
