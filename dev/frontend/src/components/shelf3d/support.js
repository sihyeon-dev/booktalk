// 3D 내 서재를 쓸 수 있는지(shelf-3d.md 7장 "대체 화면"). 못 쓰면 지금의 2D 내 서재를 보여 준다.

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
