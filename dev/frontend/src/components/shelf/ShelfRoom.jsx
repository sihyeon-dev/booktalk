import { isNightLight, itemGlyph, SLOT_POSITIONS, SLOT_TYPE_LABELS, stageLabel } from './decorView'

/**
 * 서재 방 그림(W-11·W-14): 성장 단계에 맞는 배경과 자리에 놓인 아이템. 그림 정보는 decorView.js에서 가져온다.
 *
 * - 읽기 전용(editable=false): 놓인 아이템만 그린다(다른 사람의 서재).
 * - 편집(editable): 자리마다 버튼이 생긴다. picked(보관함에서 고른 아이템)가 있으면 그 아이템을 놓을 수 있는 자리만
 *   누를 수 있고, 누르면 onSlot(slot)을 부른다. 고른 아이템이 없을 때 놓인 아이템을 누르면 onPick(itemId)로 고른다.
 */
export function ShelfRoom({ decor, placedItems, editable = false, picked = null, busy = false, onSlot, onPick }) {
  const bySlot = new Map(placedItems.map((item) => [item.slot, item]))
  const night = isNightLight(placedItems)
  const label = `${stageLabel(decor.stage)} 단계 서재${
    placedItems.length > 0 ? `, 놓인 아이템: ${placedItems.map((i) => i.name).join(', ')}` : ''
  }`

  return (
    <div
      className={`shelf-room shelf-room-at-${decor.stage.toLowerCase()}${night ? ' shelf-room-night' : ''}${
        picked ? ' shelf-room-picking' : ''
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

      {decor.slots.map(({ slot, slotType }) => {
        const position = SLOT_POSITIONS[slot]
        if (!position) return null
        const item = bySlot.get(slot)
        const style = { left: `${position.x}%`, top: `${position.y}%` }

        if (!editable) {
          return item ? (
            <span key={slot} className="shelf-room-item" style={style} title={item.name} aria-hidden="true">
              {itemGlyph(item.code)}
            </span>
          ) : null
        }

        const isPickedHere = picked && item && item.itemId === picked.itemId
        const canDrop = picked && picked.slotType === slotType && (!item || isPickedHere)
        const disabled = busy || (picked ? !canDrop || isPickedHere : !item)
        const where = SLOT_TYPE_LABELS[slotType] ?? slotType
        return (
          <button
            key={slot}
            type="button"
            className={`shelf-room-slot${item ? ' shelf-room-slot-filled' : ''}${canDrop && !isPickedHere ? ' shelf-room-slot-open' : ''}${
              isPickedHere ? ' shelf-room-slot-picked' : ''
            }`}
            style={style}
            disabled={disabled}
            aria-label={
              item
                ? `${where} 자리, ${item.name}${picked ? '' : ' (누르면 옮기거나 뺄 수 있음)'}`
                : `${where} 빈 자리${canDrop ? `, ${picked.name} 놓기` : ''}`
            }
            title={item ? item.name : where}
            onClick={() => (picked ? onSlot(slot) : onPick(item.itemId))}
          >
            {item ? itemGlyph(item.code) : null}
          </button>
        )
      })}
    </div>
  )
}
