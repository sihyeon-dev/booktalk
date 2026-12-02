// 서재 꾸미기의 "화면 표현"만 모은 곳 (prd.md 4.4, wireframe W-11).
// API는 단계(stage)·놓은 곳(placement: 면·좌표·회전)·아이템 코드(code)만 내려 준다. 2D 그림에서 어디에 그릴지는
// 여기서만 정한다. 3D 방은 components/shelf3d/가 같은 데이터를 그린다.

/** 성장 단계 이름과 한 줄 설명 */
export const STAGE_VIEW = {
  DESK: { label: '책상', desc: '책상 위에 책이 놓인 작은 공간' },
  SMALL_SHELF: { label: '작은 책장', desc: '작은 책장 하나가 생긴 방' },
  LIBRARY: { label: '도서관', desc: '큰 책장이 늘어선 도서관' },
}

export function stageLabel(stage) {
  return STAGE_VIEW[stage]?.label ?? stage
}

/** 아이템 종류(item.slotType) 이름: 어디에 놓는 물건인지 */
export const SLOT_TYPE_LABELS = {
  DESK: '책상 위',
  WINDOW: '창가',
  WALL: '벽',
  SHELF_TOP: '책장 위',
  FLOOR: '바닥',
  CEILING: '천장',
}

const clampPct = (v, lo, hi) => Math.min(hi, Math.max(lo, v))

/**
 * 3D 방 좌표(미터, shelf-3d.md 6.2)를 2D 방 그림의 대략의 위치(가로·세로 %, 아이템 중심)로 옮긴다.
 * 2D 그림은 정면에서 본 방이고 책장은 오른쪽에 그려져 있어, 책장 위 물건만 그 자리로 옮긴다.
 */
export function placementToPercent(placement, stage) {
  if (!placement) return null
  const { surface, x, y, z } = placement
  const across = (scale) => clampPct(50 + x * scale, 6, 94)
  switch (surface) {
    case 'WALL':
      return { x: across(11), y: clampPct(42 - (y - 1.2) * 14, 14, 40) }
    case 'WINDOW':
      return { x: 15, y: clampPct(47 - (z + 1.55) * 11, 21, 47) }
    case 'CEILING':
      return { x: across(10), y: 7 }
    case 'FLOOR':
      return { x: across(10), y: clampPct(80 + (z + 2.4) * 3.6, 80, 94) }
    case 'FURNITURE_TOP':
      if (stage !== 'DESK' && y > 1.5) return { x: clampPct(83 + x * 6, 72, 94), y: 12 }
      return { x: clampPct(50 + x * 12, 36, 64), y: 49 }
    default:
      return null
  }
}

/** 아이템 그림(지금은 그림 문자). 코드에 없는 아이템은 기본 그림 */
const ITEM_GLYPHS = {
  MUG: '☕',
  WINDOW_PLANT: '🪴',
  DESK_LAMP: '💡',
  POSTCARD_FRAME: '🖼️',
  BOOKEND: '📚',
  RUG: '🧶',
  CAT_FIGURE: '🐈',
  WALL_CLOCK: '🕰️',
  ARMCHAIR: '🛋️',
  GLOBE: '🌍',
  LIBRARY_LADDER: '🪜',
  CHANDELIER: '🕯️',
  READING_TABLE: '🪑',
  STAINED_WINDOW: '🪟',
  NAME_PLATE: '🏷️',
}

export function itemGlyph(code) {
  return ITEM_GLYPHS[code] ?? '✨'
}

/** 독서등을 놓으면 서재가 밤 조명으로 바뀐다(prd.md 4.4 아이템 초안) */
export function isNightLight(placedItems) {
  return placedItems.some((item) => item.code === 'DESK_LAMP')
}

/** 다음 단계까지 남은 권수. 마지막 단계면 null */
export function remainingToNext(decor) {
  if (!decor.nextStage) return null
  return Math.max(0, decor.nextStage.readCountNeeded - decor.maxReadCount)
}

/** 잠긴 아이템이 열리기까지의 안내 문구 */
export function lockHint(item, decor) {
  const left = item.unlockValue - decor.maxReadCount
  if (left > 0) return `${left}권 더 읽으면`
  return `${stageLabel(item.minStage)} 단계부터`
}

/** 완독 응답의 unlocked에 알릴 것(단계 상승 또는 새 아이템)이 있는가 */
export function hasUnlockNews(unlocked) {
  return Boolean(unlocked && (unlocked.stage || unlocked.items?.length > 0))
}

/** 이름 뒤 목적격 조사(을·를). 한글이 아니면 '을(를)' */
export function withObjectParticle(name) {
  const code = name.charCodeAt(name.length - 1) - 0xac00
  if (code < 0 || code > 11171) return `${name}을(를)`
  return `${name}${code % 28 === 0 ? '를' : '을'}`
}
