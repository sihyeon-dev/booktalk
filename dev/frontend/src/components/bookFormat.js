// 책 정보 표시 문구와 책등 색. 검색 결과(W-03)와 책 상세(W-04)가 같이 쓴다.

/**
 * 책등 색 번호 1~8 (design-system.md "책등 색 배정"): 판본 ISBN13을 숫자로 보고 ISBN13 % 8 + 1.
 * ISBN13이 없는 책(검색 결과의 selectable: false)은 제목 글자로 정해 같은 책이면 늘 같은 색이 되게 한다.
 * ISBN13(최대 9,799,999,999,999)은 Number로 정확히 표현되는 범위라 BigInt가 필요 없다.
 */
export function spineColor(isbn13, title = '') {
  if (isbn13 && /^\d{13}$/.test(isbn13)) {
    return (Number(isbn13) % 8) + 1
  }
  let sum = 0
  for (const ch of title) sum = (sum + ch.codePointAt(0)) % 8
  return sum + 1
}

/** "앙투안 드 생텍쥐페리 · 김화영 옮김". 저자·번역자가 없으면 빈 문자열. */
export function formatPeople(authors = [], translators = []) {
  const parts = []
  if (authors.length) parts.push(authors.join(', '))
  if (translators.length) parts.push(`${translators.join(', ')} 옮김`)
  return parts.join(' · ')
}

/** "2007-10-25" → "2007.10.25". 값이 없으면 빈 문자열. */
export function formatDate(date) {
  return date ? date.replaceAll('-', '.') : ''
}

/** 9000 → "9,000원" */
export function formatPrice(won) {
  return `${won.toLocaleString('ko-KR')}원`
}
