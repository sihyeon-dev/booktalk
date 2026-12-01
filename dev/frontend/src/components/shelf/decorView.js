// 서재 꾸미기의 "화면 표현"만 모은 곳 (prd.md 4.4, wireframe W-11).
// API는 단계(stage)·자리(slot)·아이템 코드(code)만 내려 준다. 그것을 어떤 그림으로 어디에 그릴지는 여기서만 정하므로,
// 나중에 3D 등 다른 표현으로 바꿀 때는 이 파일과 ShelfRoom만 바꾸면 되고 API·데이터는 그대로 쓴다.

/** 성장 단계 이름과 한 줄 설명 */
export const STAGE_VIEW = {
  DESK: { label: '책상', desc: '책상 위에 책이 놓인 작은 공간' },
  SMALL_SHELF: { label: '작은 책장', desc: '작은 책장 하나가 생긴 방' },
  LIBRARY: { label: '도서관', desc: '큰 책장이 늘어선 도서관' },
}

export function stageLabel(stage) {
  return STAGE_VIEW[stage]?.label ?? stage
}

/** 자리 종류 이름 */
export const SLOT_TYPE_LABELS = {
  DESK: '책상 위',
  WINDOW: '창가',
  WALL: '벽',
  SHELF_TOP: '책장 위',
  FLOOR: '바닥',
  CEILING: '천장',
}

/** 자리를 방 그림의 어디에 그릴지(가로·세로 %, 아이템 중심). 자리 목록 자체는 서버(decor.slots)가 정한다. */
export const SLOT_POSITIONS = {
  DESK_LEFT: { x: 42, y: 49 },
  DESK_RIGHT: { x: 58, y: 49 },
  WALL_1: { x: 45, y: 22 },
  WINDOW_1: { x: 15, y: 47 },
  SHELF_TOP_1: { x: 73, y: 12 },
  SHELF_TOP_2: { x: 83, y: 12 },
  WALL_2: { x: 57, y: 22 },
  FLOOR_1: { x: 18, y: 84 },
  FLOOR_2: { x: 77, y: 88 },
  SHELF_TOP_3: { x: 93, y: 12 },
  WALL_3: { x: 33, y: 22 },
  FLOOR_3: { x: 50, y: 91 },
  CEILING_1: { x: 50, y: 7 },
  WINDOW_2: { x: 15, y: 21 },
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
