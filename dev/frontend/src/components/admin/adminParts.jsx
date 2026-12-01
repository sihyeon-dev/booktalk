import { Search } from 'lucide-react'
import { useState } from 'react'

const GROUP = 5

/**
 * 관리자 표의 페이지 번호 (디자인 시스템 Pagination 모양, 처음·이전·1~5·다음·끝).
 * 탭 안의 상태로 페이지를 바꾸므로 주소 대신 버튼을 쓴다. page는 0부터 센다.
 */
export function AdminPagination({ page, totalPages, onChange }) {
  if (totalPages <= 1) return null
  const current = page + 1
  const start = Math.floor((current - 1) / GROUP) * GROUP + 1
  const numbers = []
  for (let n = start; n <= Math.min(start + GROUP - 1, totalPages); n += 1) numbers.push(n)
  const step = (label, target, enabled) => (
    <button type="button" disabled={!enabled} onClick={() => onChange(target - 1)}>
      {label}
    </button>
  )
  return (
    <nav className="bt-pages admin-pages" aria-label="페이지 번호">
      {step('처음', 1, current > 1)}
      {step('이전', current - 1, current > 1)}
      {numbers.map((n) => (
        <button
          key={n}
          type="button"
          aria-current={n === current ? 'page' : undefined}
          onClick={() => onChange(n - 1)}
        >
          {n}
        </button>
      ))}
      {step('다음', current + 1, current < totalPages)}
      {step('끝', totalPages, current < totalPages)}
    </nav>
  )
}

/** 검색창. 제출할 때만 onSearch(앞뒤 공백 뗀 검색어)를 부른다. */
export function AdminSearch({ placeholder, onSearch }) {
  const [value, setValue] = useState('')
  return (
    <form
      className="admin-search"
      role="search"
      onSubmit={(event) => {
        event.preventDefault()
        onSearch(value.trim())
      }}
    >
      <input
        className="bt-input"
        type="search"
        value={value}
        maxLength={100}
        placeholder={placeholder}
        aria-label={placeholder}
        onChange={(event) => setValue(event.target.value)}
      />
      <button type="submit" className="bt-btn bt-btn-sm">
        <Search className="bt-icon" aria-hidden="true" />
        검색
      </button>
    </form>
  )
}

/** 고르기 버튼 줄(디자인 시스템 sort). options: [{ value, label }] */
export function AdminFilter({ label, options, value, onChange }) {
  return (
    <div className="bt-sort" role="group" aria-label={label}>
      {options.map((option) => (
        <button
          key={option.label}
          type="button"
          aria-pressed={option.value === value}
          onClick={() => onChange(option.value)}
        >
          {option.label}
        </button>
      ))}
    </div>
  )
}

/** 표 아래 상태 줄: 불러오는 중, 오류, 빈 목록. 관리자 권한이 토큰에 아직 없으면(403) 다시 로그인하라고 안내한다. */
export function AdminListStatus({ loading, error, empty, emptyText }) {
  if (error) {
    const text =
      error.code === 'FORBIDDEN'
        ? '관리자 권한이 아직 적용되지 않았습니다. 로그아웃한 뒤 다시 로그인해 주세요.'
        : error.message
    return (
      <p className="bt-status admin-error" role="alert">
        {text}
      </p>
    )
  }
  if (loading) {
    return (
      <p className="bt-status" role="status">
        불러오는 중
      </p>
    )
  }
  if (empty) return <p className="bt-status">{emptyText}</p>
  return null
}
