import { isNightLight, itemGlyph, placementToPercent, stageLabel } from './decorView'
import { SURFACE_LABELS } from '../shelf3d/placement'

/**
 * 서재 방 그림(W-11·W-14)의 2D 표현: 성장 단계에 맞는 배경과 놓인 아이템. 3D 방의 좌표(shelf-3d.md 6.2)를
 * 정면에서 본 대략의 위치로 옮겨 그림 문자로 보여 준다(decorView.placementToPercent).
 *
 * - 읽기 전용(editable=false): 놓인 아이템만 그린다(다른 사람의 서재).
 * - 편집(editable): 놓인 아이템을 누르면 onPick(itemId)로 고른다. 위치를 정해 놓기는 3D 화면에서 하고,
 *   2D 대체 화면은 ShelfDecor의 "빈 곳에 놓기"(그 면의 빈 곳을 자동으로 찾음)를 쓴다.
 */
export function ShelfRoom({ decor, placedItems, editable = false, pickedId = null, busy = false, onPick }) {
  const night = isNightLight(placedItems)
  const label = `${stageLabel(decor.stage)} 단계 서재${
    placedItems.length > 0 ? `, 놓인 아이템: ${placedItems.map((i) => i.name).join(', ')}` : ''
  }`

  return (
    <div
      className={`shelf-room shelf-room-at-${decor.stage.toLowerCase()}${night ? ' shelf-room-night' : ''}${
        pickedId != null ? ' shelf-room-picking' : ''
      }`}
      role={editable ? 'group' : 'img'}
      aria-label={label}
    >
      <div className="shelf-room-wall" aria-hidden="true" />
      <div className="shelf-room-floor" aria-hidden="true" />
      <div className="shelf-room-window" aria-hidden="true" />
      {decor.stage !== 'DESK' && <div className="shelf-room-bookcase" aria-hidden="true" />}
      <div className="shelf-room-desk" aria-hidden="true">
        <span className="shelf-room-desk-books" />
      </div>

      {placedItems.map((item) => {
        const at = placementToPercent(item.placement, decor.stage)
        if (!at) return null
        const style = { left: `${at.x}%`, top: `${at.y}%` }
        if (!editable) {
          return (
            <span key={item.itemId} className="shelf-room-item" style={style} title={item.name} aria-hidden="true">
              {itemGlyph(item.code)}
            </span>
          )
        }
        const isPicked = item.itemId === pickedId
        const where = SURFACE_LABELS[item.placement.surface] ?? ''
        return (
          <button
            key={item.itemId}
            type="button"
            className={`shelf-room-slot shelf-room-slot-filled${isPicked ? ' shelf-room-slot-picked' : ''}`}
            style={style}
            disabled={busy}
            aria-pressed={isPicked}
            aria-label={`${where}의 ${item.name} (누르면 다시 놓거나 뺄 수 있음)`}
            title={item.name}
            onClick={() => onPick(item.itemId)}
          >
            {itemGlyph(item.code)}
          </button>
        )
      })}
    </div>
  )
}
