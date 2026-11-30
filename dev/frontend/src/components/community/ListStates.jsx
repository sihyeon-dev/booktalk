// 커뮤니티 화면의 불러오는 중·빈 상태·오류 (wireframe.md 3장, 디자인 시스템 ListStatus).

export function Loading() {
  return (
    <div className="bt-status" role="status">
      <span className="bt-dots" aria-hidden="true">
        <i />
        <i />
        <i />
      </span>
      불러오는 중
    </div>
  )
}

/** 빈 상태·오류 상자. children은 버튼·링크. */
export function Notice({ title, description, alert = false, children }) {
  return (
    <div className="bt-empty" role={alert ? 'alert' : undefined}>
      <div className="bt-empty-shelf" aria-hidden="true">
        <i style={{ height: 40 }} />
        <i style={{ height: 48 }} />
        <i style={{ height: 34 }} />
      </div>
      <h2 className="bt-empty-title">{title}</h2>
      {description && <p className="bt-empty-desc">{description}</p>}
      {children}
    </div>
  )
}
