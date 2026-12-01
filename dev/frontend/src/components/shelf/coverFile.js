// 서재 표지로 올릴 수 있는 형식·크기 (api-spec.md 5.1). 서버도 같은 기준으로 다시 검사한다.

export const COVER_ACCEPT = '.jpg,.jpeg,.png,.webp,image/jpeg,image/png,image/webp'
const COVER_TYPES = ['image/jpeg', 'image/png', 'image/webp']
const COVER_EXTENSIONS = ['jpg', 'jpeg', 'png', 'webp']
const COVER_MAX_BYTES = 2 * 1024 * 1024

/** 올리기 전에 형식·크기를 미리 본다. 문제가 있으면 문구, 없으면 null */
export function checkCoverFile(file) {
  const ext = file.name.includes('.') ? file.name.split('.').pop().toLowerCase() : ''
  if (!COVER_TYPES.includes(file.type) || !COVER_EXTENSIONS.includes(ext)) {
    return 'jpg·png·webp 이미지만 올릴 수 있습니다.'
  }
  if (file.size > COVER_MAX_BYTES) {
    return '표지 이미지는 2MB 이하만 올릴 수 있습니다.'
  }
  return null
}
