import { Modal } from '../Modal'
import { itemGlyph, stageLabel } from './decorView'

/**
 * 완독으로 단계가 오르거나 새 아이템을 얻었을 때의 알림(prd.md 4.4, W-11). 완독 응답의 unlocked를 그대로 받는다.
 * 책 패널(BookPanel) 밖에서, 내 서재 화면이 응답을 받아 띄운다.
 */
export function UnlockNotice({ unlocked, onClose }) {
  const { stage, items } = unlocked
  return (
    <Modal
      title={stage ? '서재가 커졌습니다' : '새 아이템을 얻었습니다'}
      onClose={onClose}
      footer={
        <button type="button" className="bt-btn bt-btn-primary" onClick={onClose}>
          확인
        </button>
      }
    >
      <div className="shelf-unlock">
        {stage && (
          <p className="shelf-unlock-stage">
            서재가 <b>{stageLabel(stage)}</b>으로 커졌습니다. 아이템을 놓을 자리도 늘었습니다.
          </p>
        )}
        {items.length > 0 && (
          <>
            {stage && <p className="shelf-unlock-sub">새 아이템을 얻었습니다.</p>}
            <ul className="shelf-unlock-items">
              {items.map((item) => (
                <li key={item.itemId}>
                  <span className="shelf-item-glyph" aria-hidden="true">
                    {itemGlyph(item.code)}
                  </span>
                  {item.name}
                </li>
              ))}
            </ul>
            <p className="shelf-unlock-sub">보관함에서 골라 서재에 놓아 보세요.</p>
          </>
        )}
      </div>
    </Modal>
  )
}

