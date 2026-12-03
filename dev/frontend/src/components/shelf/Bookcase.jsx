import { useLayoutEffect, useRef, useState } from 'react'
import { spineColor } from '../bookFormat'
import { bookColor, isLightColor } from '../shelf3d/roomSpec'
import { readStatusLabel, spineSize, splitIntoRows } from './shelfFormat'

const SHELF_PADDING = 32 // .bt-shelf의 좌우 안쪽 여백 합

/**
 * 책장(W-11): 책등을 선반 너비에 맞춰 여러 단으로 꽂는다. 책등을 누르면 책 패널이 열리고,
 * 끌어다 놓으면 순서가 바뀐다(브라우저 기본 drag and drop). 마우스 없이는 책 패널의 앞으로·뒤로 버튼을 쓴다.
 */
export function Bookcase({ books, selectedId, onSelect, onMove, moveDisabled }) {
  const ref = useRef(null)
  const [width, setWidth] = useState(0)
  const [dragId, setDragId] = useState(null)
  const [dropAt, setDropAt] = useState(null) // 끼워 넣을 자리(0 ~ 책 수)

  useLayoutEffect(() => {
    const element = ref.current
    // 책등이 놓이는 너비 = 책장 안쪽(clientWidth에서 책장 여백을 뺀 값) - 선반 여백
    const measure = () => {
      const style = getComputedStyle(element)
      const casePadding = parseFloat(style.paddingLeft) + parseFloat(style.paddingRight)
      setWidth(element.clientWidth - casePadding - SHELF_PADDING)
    }
    measure()
    const observer = new ResizeObserver(measure)
    observer.observe(element)
    return () => observer.disconnect()
  }, [])

  function endDrag() {
    setDragId(null)
    setDropAt(null)
  }

  /** 책등의 왼쪽 절반이면 그 앞, 오른쪽 절반이면 그 뒤 */
  function overSpine(event, index) {
    if (dragId == null) return
    event.preventDefault()
    event.stopPropagation()
    const rect = event.currentTarget.getBoundingClientRect()
    setDropAt(event.clientX > rect.left + rect.width / 2 ? index + 1 : index)
  }

  /** 선반의 빈 곳이면 그 단의 맨 끝 */
  function overShelf(event, row) {
    if (dragId == null) return
    event.preventDefault()
    setDropAt(row.start + row.books.length)
  }

  function drop(event) {
    event.preventDefault()
    if (dragId != null && dropAt != null) onMove(dragId, dropAt)
    endDrag()
  }

  return (
    <div className="shelf-case" ref={ref}>
      {width > 0 &&
        splitIntoRows(books, width).map((row) => (
          <div
            key={row.start}
            className="bt-shelf shelf-row"
            onDragOver={(e) => overShelf(e, row)}
            onDrop={drop}
          >
            {row.books.map((item, i) => {
              const index = row.start + i
              const { isbn13, title } = item.book
              const isLastInRow = i === row.books.length - 1
              const marker =
                dropAt === index ? ' shelf-drop-before' : isLastInRow && dropAt === index + 1 ? ' shelf-drop-after' : ''
              // 책등 색은 서버가 정한 값(사진·올린 표지면 그 이미지의 대표 색, shelf-3d.md 5.2)을 3D와 똑같이 쓴다.
              // 글자색도 3D처럼 바탕 밝기로 고른다. 클래스(bt-cN)는 값이 없을 때의 기본값으로만 남는다.
              const color = bookColor(item)
              const spineStyle = { backgroundColor: color, color: isLightColor(color) ? '#1b1e24' : '#ffffff' }
              return (
                <button
                  key={item.shelfBookId}
                  type="button"
                  className={`bt-spine bt-c${spineColor(isbn13, title)}${spineSize(isbn13).className}${
                    dragId === item.shelfBookId ? ' shelf-dragging' : ''
                  }${marker}`}
                  style={spineStyle}
                  aria-pressed={selectedId === item.shelfBookId}
                  aria-label={`${title}, ${readStatusLabel(item.readStatus)}`}
                  title={title}
                  draggable={!moveDisabled}
                  onClick={() => onSelect(item.shelfBookId)}
                  onDragStart={(e) => {
                    e.dataTransfer.effectAllowed = 'move'
                    // Firefox는 데이터를 넣어야 끌기가 시작된다.
                    e.dataTransfer.setData('text/plain', title)
                    setDragId(item.shelfBookId)
                  }}
                  onDragOver={(e) => overSpine(e, index)}
                  onDragEnd={endDrag}
                >
                  <span className="bt-spine-band" aria-hidden="true" />
                  <span className="bt-spine-title">{title}</span>
                </button>
              )
            })}
          </div>
        ))}
    </div>
  )
}
