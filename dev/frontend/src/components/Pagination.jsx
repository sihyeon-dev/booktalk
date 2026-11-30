import { Link } from 'react-router'

const GROUP = 5

/**
 * 페이지 번호 (prd.md 4.7: 처음·이전·1~5·다음·끝, 디자인 시스템 Pagination).
 * page와 totalPages는 1부터 센 번호. makeLink(번호)가 그 페이지의 주소를 만든다.
 * 갈 수 없는 칸은 링크 대신 흐린 글자로 둔다.
 */
export function Pagination({ page, totalPages, makeLink }) {
  if (totalPages <= 1) return null
  const start = Math.floor((page - 1) / GROUP) * GROUP + 1
  const numbers = []
  for (let n = start; n <= Math.min(start + GROUP - 1, totalPages); n += 1) numbers.push(n)

  const step = (label, target, enabled) =>
    enabled ? (
      <Link to={makeLink(target)}>{label}</Link>
    ) : (
      <span aria-disabled="true">{label}</span>
    )

  return (
    <nav className="bt-pages" aria-label="페이지 번호">
      {step('처음', 1, page > 1)}
      {step('이전', page - 1, page > 1)}
      {numbers.map((n) => (
        <Link key={n} to={makeLink(n)} aria-current={n === page ? 'page' : undefined}>
          {n}
        </Link>
      ))}
      {step('다음', page + 1, page < totalPages)}
      {step('끝', totalPages, page < totalPages)}
    </nav>
  )
}
