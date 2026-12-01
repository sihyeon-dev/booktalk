import { BarChart3, ChevronDown } from 'lucide-react'
import { useEffect, useId, useState } from 'react'
import { fetchMyShelfStats, fetchShelfStats } from '../../api/shelves'

/**
 * 독서 통계 (prd.md 4.4 "읽은 권수와 독서 통계 확인", api-spec.md 5.1·5.2).
 * 접힌 채로 시작하고, 펼칠 때 불러온다. 월별 완독 수는 CSS 막대 그래프로 그린다(차트 라이브러리 없음).
 *
 * - shelfId가 없으면 내 서재(/api/shelves/me/stats), 있으면 그 서재(읽기 전용).
 * - refreshKey가 바뀌면(완독·책 빼기로 요약 통계가 바뀜) 펼쳐 있을 때 다시 불러온다.
 */
export function ReadingStats({ shelfId = null, refreshKey = '' }) {
  const [open, setOpen] = useState(false)
  const [year, setYear] = useState(null)
  const [reloadSeq, setReloadSeq] = useState(0)
  const requestKey = `${shelfId}#${year}#${refreshKey}#${reloadSeq}`
  const [result, setResult] = useState({ key: null, stats: null, error: null })
  const bodyId = useId()

  useEffect(() => {
    if (!open) return undefined
    const controller = new AbortController()
    const options = { signal: controller.signal }
    const request = shelfId ? fetchShelfStats(shelfId, { year }, options) : fetchMyShelfStats({ year }, options)
    request
      .then((stats) => setResult({ key: requestKey, stats, error: null }))
      .catch((error) => {
        if (!controller.signal.aborted) setResult({ key: requestKey, stats: null, error })
      })
    return () => controller.abort()
  }, [open, shelfId, year, requestKey])

  const loaded = result.key === requestKey
  // 연도를 바꾸는 동안에는 이전 결과를 흐리게 남겨 둔다(화면이 튀지 않게).
  const stats = result.stats
  const error = loaded ? result.error : null

  return (
    <section className="shelf-reading-stats" aria-label="독서 통계">
      <button
        type="button"
        className="shelf-reading-stats-toggle"
        aria-expanded={open}
        aria-controls={bodyId}
        onClick={() => setOpen((v) => !v)}
      >
        <BarChart3 className="bt-icon" aria-hidden="true" />
        <span>독서 통계</span>
        <ChevronDown className="bt-icon shelf-reading-stats-chevron" aria-hidden="true" />
      </button>
      {open && (
        <div id={bodyId} className="shelf-reading-stats-body">
          {error ? (
            <div className="bt-status" role="alert">
              {error.message}
              <button type="button" className="bt-btn bt-btn-sm" onClick={() => setReloadSeq((n) => n + 1)}>
                다시 시도
              </button>
            </div>
          ) : !stats ? (
            <div className="bt-status" role="status">
              <span className="bt-dots" aria-hidden="true">
                <i />
                <i />
                <i />
              </span>
              불러오는 중
            </div>
          ) : (
            <StatsView stats={stats} busy={!loaded} onYear={setYear} />
          )}
        </div>
      )}
    </section>
  )
}

function StatsView({ stats, busy, onYear }) {
  const max = Math.max(...stats.months.map((m) => m.count), 0)
  const best = max > 0 ? stats.months.find((m) => m.count === max) : null
  const summary = [
    { label: '완독', value: stats.finishedCount, unit: '회' },
    { label: '완독한 책', value: stats.bookCount, unit: '권' },
    { label: '다시 읽기', value: stats.rereadCount, unit: '회' },
    { label: '가장 많이 읽은 달', value: best ? best.month : '-', unit: best ? '월' : '' },
  ]

  return (
    <div className="shelf-reading-stats-view" aria-busy={busy}>
      <div className="shelf-reading-stats-head">
        <label className="shelf-reading-stats-year">
          <span className="bt-muted">연도</span>
          <select className="bt-input" value={stats.year} onChange={(e) => onYear(Number(e.target.value))}>
            {stats.years.map((y) => (
              <option key={y} value={y}>
                {y}년
              </option>
            ))}
          </select>
        </label>
        <p className="shelf-hint shelf-reading-stats-note">같은 책을 다시 완독하면 따로 셉니다.</p>
      </div>

      <dl className="shelf-stats shelf-reading-stats-summary">
        {summary.map((item) => (
          <div key={item.label}>
            <dt>{item.label}</dt>
            <dd>
              <b>{item.value}</b>
              {item.unit}
            </dd>
          </div>
        ))}
      </dl>

      {stats.finishedCount === 0 ? (
        <div className="bt-empty shelf-reading-stats-empty">
          <h3 className="bt-empty-title">{stats.year}년에 완독한 책이 없습니다</h3>
          <p className="bt-empty-desc">책 패널에서 완독으로 바꾸면 그 달의 막대가 올라갑니다.</p>
        </div>
      ) : (
        <>
          <MonthlyBars year={stats.year} months={stats.months} max={max} />
          {stats.topAuthors.length > 0 && (
            <div className="shelf-reading-stats-authors">
              <h3 className="shelf-reading-stats-subtitle">많이 읽은 저자</h3>
              <ol>
                {stats.topAuthors.map((a) => (
                  <li key={a.name}>
                    <span>{a.name}</span>
                    <b>{a.count}회</b>
                  </li>
                ))}
              </ol>
            </div>
          )}
        </>
      )}
    </div>
  )
}

/** 월별 막대. 높이는 그 해 가장 많은 달을 100%로 한다. 표로도 읽히도록 각 막대에 aria-label을 단다. */
function MonthlyBars({ year, months, max }) {
  return (
    <figure className="shelf-bars-figure">
      <figcaption className="shelf-reading-stats-subtitle">{year}년 월별 완독</figcaption>
      <ol className="shelf-bars">
        {months.map((m) => (
          <li key={m.month} aria-label={`${m.month}월 ${m.count}회`}>
            <span className="shelf-bar-value" aria-hidden="true">
              {m.count > 0 ? m.count : ''}
            </span>
            <span className="shelf-bar-track" aria-hidden="true">
              <span
                className={m.count === max ? 'shelf-bar shelf-bar-top' : 'shelf-bar'}
                style={{ height: max > 0 ? `${(m.count / max) * 100}%` : 0 }}
              />
            </span>
            <span className="shelf-bar-label" aria-hidden="true">
              {m.month}
            </span>
          </li>
        ))}
      </ol>
    </figure>
  )
}
