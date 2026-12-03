// 서재 화면(W-11·W-12)이 같이 쓰는 값과 계산.

export const READ_STATUSES = [
  { value: 'BEFORE', label: '읽기 전' },
  { value: 'READING', label: '읽는 중' },
  { value: 'DONE', label: '완독' },
]

export function readStatusLabel(status) {
  return READ_STATUSES.find((s) => s.value === status)?.label ?? ''
}

export const REVIEW_MAX = 100

// 책등 두께 3가지(components.css의 .bt-spine 기본·w-s·w-l 너비). 같은 책은 늘 같은 두께가 되도록 ISBN으로 정한다.
const SPINE_SIZES = [
  { className: ' w-s', width: 30 },
  { className: '', width: 36 },
  { className: ' w-l', width: 44 },
]
const SPINE_GAP = 3 // .bt-shelf의 책등 사이 간격

export function spineSize(isbn13) {
  return SPINE_SIZES[Number(String(isbn13).slice(-4, -1)) % SPINE_SIZES.length]
}

/**
 * 책을 선반 너비에 맞춰 여러 단으로 나눈다(db-design.md: 몇 단에 나눠 보일지는 프론트가 계산).
 * @returns {{ start: number, books: object[] }[]} start는 그 단 첫 책의 책장 순서(0부터)
 */
export function splitIntoRows(books, width) {
  const rows = []
  let row = null
  let used = 0
  books.forEach((book, index) => {
    const spine = spineSize(book.book.isbn13).width
    if (!row || used + SPINE_GAP + spine > width) {
      row = { start: index, books: [] }
      rows.push(row)
      used = spine
    } else {
      used += SPINE_GAP + spine
    }
    row.books.push(book)
  })
  return rows
}

/**
 * fromId 책을 insertAt 자리(옮기기 전 목록 기준, 0 ~ 길이)에 끼워 넣은 새 목록. 자리가 그대로면 null.
 */
export function moveBook(books, fromId, insertAt) {
  const from = books.findIndex((b) => b.shelfBookId === fromId)
  if (from < 0) return null
  const to = insertAt > from ? insertAt - 1 : insertAt
  if (to === from || to < 0 || to >= books.length) return null
  const next = books.slice()
  const [moved] = next.splice(from, 1)
  next.splice(to, 0, moved)
  return next
}

/** 완독·책 빼기로 요약 통계가 바뀌면 독서 통계도 다시 불러오게 하는 값 */
export function statsKey(stats) {
  return `${stats.bookCount}-${stats.readCount}-${stats.finishedThisMonth}`
}
