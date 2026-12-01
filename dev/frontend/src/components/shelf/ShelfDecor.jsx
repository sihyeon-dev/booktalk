import { useState } from 'react'
import { useToast } from '../toastContext'
import { itemGlyph, lockHint, SLOT_TYPE_LABELS, withObjectParticle } from './decorView'
import { ShelfRoom } from './ShelfRoom'
import { StageProgress } from './StageProgress'

/**
 * 내 서재 꾸미기(W-11): 단계·방 그림·보관함. 보관함이나 방에서 아이템을 고르면 놓을 수 있는 자리가 밝아지고,
 * 자리를 누르면 놓거나 옮긴다. 고른 아이템이 놓여 있으면 "보관함으로"로 뺀다. 놓기·빼기는 서재 주인만 한다(prd.md 4.4).
 * 아이템 목록은 부모(useShelfItems)가 갖고, 여기서는 고르기 상태만 갖는다.
 */
export function ShelfDecor({ decor, shelfItems }) {
  const { showToast } = useToast()
  const [pickedId, setPickedId] = useState(null)
  const [busy, setBusy] = useState(false)
  const { items, placedItems } = shelfItems
  const picked = items.find((i) => i.itemId === pickedId && i.unlocked) ?? null
  const stored = items.filter((i) => i.unlocked && !i.slot)
  const locked = items.filter((i) => !i.unlocked)

  async function placeTo(slot) {
    if (!picked) return
    setBusy(true)
    try {
      await shelfItems.place(picked.itemId, slot)
      showToast(slot ? `${withObjectParticle(picked.name)} 놓았습니다.` : `${withObjectParticle(picked.name)} 보관함에 넣었습니다.`)
      setPickedId(null)
    } catch (e) {
      if (e.status !== 401) showToast(e.message, 'error')
    } finally {
      setBusy(false)
    }
  }

  function toggle(itemId) {
    setPickedId((id) => (id === itemId ? null : itemId))
  }

  return (
    <section className="shelf-decor" aria-label="서재 꾸미기">
      <StageProgress decor={decor} />
      <ShelfRoom
        decor={decor}
        placedItems={shelfItems.loaded ? placedItems : decor.placedItems}
        editable={shelfItems.loaded}
        picked={picked}
        busy={busy}
        onSlot={placeTo}
        onPick={toggle}
      />

      {picked && (
        <div className="shelf-decor-picking" role="status">
          <span>
            {withObjectParticle(picked.name)} {picked.slot ? '옮길' : '놓을'} <b>{SLOT_TYPE_LABELS[picked.slotType]}</b>{' '}
            자리를 고르세요.
          </span>
          <span className="bt-row">
            {picked.slot && (
              <button type="button" className="bt-btn bt-btn-sm" disabled={busy} onClick={() => placeTo(null)}>
                보관함으로
              </button>
            )}
            <button type="button" className="bt-btn bt-btn-quiet bt-btn-sm" onClick={() => setPickedId(null)}>
              취소
            </button>
          </span>
        </div>
      )}

      {shelfItems.error ? (
        <p className="bt-muted shelf-decor-note" role="alert">
          아이템을 불러오지 못했습니다. {shelfItems.error.message}
        </p>
      ) : shelfItems.loaded ? (
        <div className="shelf-drawer">
          <div>
            <h3 className="shelf-drawer-title">
              보관함 <span>{stored.length}</span>
            </h3>
            {stored.length === 0 ? (
              <p className="shelf-decor-note">
                {placedItems.length > 0
                  ? '얻은 아이템을 모두 놓았습니다. 놓인 아이템을 누르면 옮기거나 뺄 수 있습니다.'
                  : '책을 완독하면 아이템이 열립니다.'}
              </p>
            ) : (
              <ul className="shelf-items">
                {stored.map((item) => (
                  <li key={item.itemId}>
                    <button
                      type="button"
                      className="shelf-item-chip"
                      aria-pressed={pickedId === item.itemId}
                      disabled={busy}
                      onClick={() => toggle(item.itemId)}
                    >
                      <span className="shelf-item-glyph" aria-hidden="true">
                        {itemGlyph(item.code)}
                      </span>
                      {item.name}
                      <small>{SLOT_TYPE_LABELS[item.slotType]}</small>
                    </button>
                  </li>
                ))}
              </ul>
            )}
          </div>
          {locked.length > 0 && (
            <div>
              <h3 className="shelf-drawer-title">
                잠긴 아이템 <span>{locked.length}</span>
              </h3>
              <ul className="shelf-items">
                {locked.map((item) => (
                  <li key={item.itemId}>
                    <span className="shelf-item-chip shelf-item-locked">
                      <span className="shelf-item-glyph" aria-hidden="true">
                        {itemGlyph(item.code)}
                      </span>
                      {item.name}
                      <small>{lockHint(item, decor)}</small>
                    </span>
                  </li>
                ))}
              </ul>
            </div>
          )}
        </div>
      ) : null}
    </section>
  )
}
