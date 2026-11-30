/** 아직 만들지 않은 화면 자리. 디자인 시스템 ListStatus의 빈 상태(빈 책등) 모양을 쓴다. */
export function PagePlaceholder({ title, description }) {
  return (
    <div className="bt-empty">
      <div className="bt-empty-shelf" aria-hidden="true">
        <i style={{ height: 40 }} />
        <i style={{ height: 48 }} />
        <i style={{ height: 34 }} />
      </div>
      <h2 className="bt-empty-title">{title}</h2>
      {description && <p className="bt-empty-desc">{description}</p>}
    </div>
  )
}
