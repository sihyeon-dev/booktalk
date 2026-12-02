// 3D 내 서재를 쓸 수 있는지(shelf-3d.md 7장 "대체 화면"). 못 쓰면 지금의 2D 내 서재를 보여 준다.

const VIEW_KEY = 'booktalk.shelfView'

/** WebGL을 만들 수 있는가 */
export function hasWebGL() {
  try {
    const canvas = document.createElement('canvas')
    return Boolean(canvas.getContext('webgl2') || canvas.getContext('webgl'))
  } catch {
    return false
  }
}

/** 운영체제의 "움직임 줄이기" 설정 */
export function prefersReducedMotion() {
  return typeof matchMedia === 'function' && matchMedia('(prefers-reduced-motion: reduce)').matches
}

/** 3D를 못 쓰는 이유. 쓸 수 있으면 null */
export function why3DUnavailable() {
  if (!hasWebGL()) return 'webgl'
  if (prefersReducedMotion()) return 'reducedMotion'
  return null
}

/** 이 브라우저에서 사용자가 고른 보기('3d' | '2d'). 없으면 null. 저장소를 못 쓰는 환경이면 null */
export function savedShelfView() {
  try {
    const v = localStorage.getItem(VIEW_KEY)
    return v === '2d' || v === '3d' ? v : null
  } catch {
    return null
  }
}

export function saveShelfView(view) {
  try {
    localStorage.setItem(VIEW_KEY, view)
  } catch {
    // 저장할 수 없으면 이번 화면에서만 바뀐다
  }
}
