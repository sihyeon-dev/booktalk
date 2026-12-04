import { Search } from 'lucide-react'
import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useLocation, useSearchParams } from 'react-router'
import { fetchMostReadWorks, fetchMostTalkedWorks, searchBooks } from '../api/books'
import { BookCover } from '../components/BookCover'
import { formatDate, formatPeople, spineColor } from '../components/bookFormat'
import '../styles/books.css'

const PAGE_SIZE = 20
const LAST_PAGE = 49 // 카카오는 50페이지까지만 준다(api-spec.md 3장, page 0~49)
const QUERY_MAX = 100
const RANK_SIZE = 10 // 첫 화면 두 목록은 각 최대 10권(prd.md 4.2)

const TARGETS = [
  { value: '', label: '전체' },
  { value: 'title', label: '제목' },
  { value: 'person', label: '저자' },
  { value: 'publisher', label: '출판사' },
  { value: 'isbn', label: 'ISBN' },
]
const SORTS = [
  { value: '', label: '정확도순' },
  { value: 'latest', label: '최신순' },
]
// 검색 전 화면의 예시 검색어(prd.md 4.2: 프론트 고정 문구)
const EXAMPLE_QUERIES = ['어린 왕자', '데미안', '채식주의자', '클린 코드']

const TARGET_VALUES = TARGETS.map((t) => t.value)
const SORT_VALUES = SORTS.map((s) => s.value)

/** 검색 오류를 화면 문구로. 429는 Retry-After 60초(api-spec.md 3장). */
function errorMessage(error) {
  if (error?.code === 'TOO_MANY_REQUESTS') return '검색을 너무 자주 했습니다. 1분 뒤에 다시 검색해 주세요.'
  if (error?.code === 'INVALID_INPUT') return '검색어를 확인해 주세요. 1~100자로 입력할 수 있습니다.'
  return error?.message ?? '검색하지 못했습니다. 잠시 후 다시 시도해 주세요.'
}

/**
 * 책 메뉴 W-20(검색 전) + 책 검색 결과 W-03 (prd.md 4.2, api-spec.md 3장).
 * 검색 조건은 주소(?q=&target=&sort=)에 둔다. 책 상세에서 돌아와도, 새로고침해도 같은 검색이 다시 열린다.
 * 검색 전에는 "지금 대화가 많은 책·회원들이 많이 완독한 책" 두 목록(W-20)을 보여 주고, 둘 다 비면 검색 안내·예시 검색어를 보여 준다.
 */
export function BooksPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const query = (searchParams.get('q') ?? '').trim()
  const target = TARGET_VALUES.includes(searchParams.get('target') ?? '') ? (searchParams.get('target') ?? '') : ''
  const sort = SORT_VALUES.includes(searchParams.get('sort') ?? '') ? (searchParams.get('sort') ?? '') : ''

  function search(next) {
    const params = {}
    const q = next.query ?? query
    const t = next.target ?? target
    const s = next.sort ?? sort
    if (q) params.q = q
    if (t) params.target = t
    if (s) params.sort = s
    setSearchParams(params)
  }

  return (
    <>
      <div className="page-head compact-list-head">
        <h1 className="bt-h1">책</h1>
        {/* 주소의 검색어가 바뀌면(예시 검색어, 뒤로 가기) 입력칸도 그 값으로 다시 채운다 */}
        <SearchForm key={`${query}|${target}`} query={query} target={target} onSearch={search} />
      </div>
      {query ? (
        <SearchResults key={`${query}|${target}|${sort}`} query={query} target={target} sort={sort} onSort={(s) => search({ sort: s })} />
      ) : (
        <BooksHome onPick={(q) => search({ query: q, target: '' })} />
      )}
    </>
  )
}

function SearchForm({ query, target, onSearch }) {
  const [text, setText] = useState(query)
  const [targetValue, setTargetValue] = useState(target)
  const [error, setError] = useState(null)

  function submit(event) {
    event.preventDefault()
    const q = text.trim()
    if (!q) {
      setError('검색어를 입력해 주세요.')
      return
    }
    setError(null)
    onSearch({ query: q, target: targetValue })
  }

  return (
    <form className="book-search" role="search" onSubmit={submit} noValidate>
      <div className="bt-input-row">
        <select
          className="bt-input book-search-target"
          aria-label="검색 대상"
          value={targetValue}
          onChange={(e) => setTargetValue(e.target.value)}
        >
          {TARGETS.map((t) => (
            <option key={t.value} value={t.value}>
              {t.label}
            </option>
          ))}
        </select>
        <input
          className="bt-input"
          type="search"
          aria-label="책 검색어"
          placeholder="제목, 저자, 출판사, ISBN으로 책을 찾아보세요"
          maxLength={QUERY_MAX}
          value={text}
          aria-invalid={error ? 'true' : undefined}
          aria-describedby={error ? 'book-search-error' : undefined}
          onChange={(e) => setText(e.target.value)}
        />
        <button type="submit" className="bt-btn bt-btn-primary">
          <Search className="bt-icon" aria-hidden="true" />
          검색
        </button>
      </div>
      {error && (
        <p id="book-search-error" className="bt-help bt-help-error">
          {error}
        </p>
      )}
    </form>
  )
}

/**
 * W-20 검색 전 화면: 두 목록을 함께 부르고, 비어 있는(또는 불러오지 못한) 목록은 줄째 숨긴다.
 * 둘 다 없으면 검색 안내. 목록은 보조 정보라 오류 문구를 따로 띄우지 않는다(검색은 그대로 쓸 수 있음).
 */
function BooksHome({ onPick }) {
  // 화면이 열리자마자 부르므로 null(불러오는 중)로 시작한다.
  const [lists, setLists] = useState(null)

  useEffect(() => {
    const controller = new AbortController()
    const options = { signal: controller.signal }
    // 한쪽이 실패해도 다른 쪽은 보여 준다.
    const safe = (promise) => promise.catch(() => [])
    Promise.all([
      safe(fetchMostTalkedWorks({ size: RANK_SIZE }, options)),
      safe(fetchMostReadWorks({ size: RANK_SIZE }, options)),
    ]).then(([talked, read]) => {
      if (!controller.signal.aborted) setLists({ talked, read })
    })
    return () => controller.abort()
  }, [])

  if (!lists) {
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
  if (lists.talked.length === 0 && lists.read.length === 0) {
    return <SearchGuide onPick={onPick} />
  }
  return (
    <div className="works-home">
      {lists.talked.length > 0 && (
        <WorkRow
          id="works-talked"
          title="지금 대화가 많은 책"
          desc="최근 24시간 동안 대화방에서 이야기가 많았던 책"
          works={lists.talked}
          countLabel={(n) => `대화 ${n.toLocaleString('ko-KR')}개`}
        />
      )}
      {lists.read.length > 0 && (
        <WorkRow
          id="works-read"
          title="회원들이 많이 완독한 책"
          desc="서재에서 완독으로 표시한 회원이 많은 순서"
          works={lists.read}
          countLabel={(n) => `${n.toLocaleString('ko-KR')}명이 읽음`}
        />
      )}
    </div>
  )
}

/** 표지 카드 가로 한 줄. 카드를 누르면 대표 판본의 책 상세로 간다(api-spec.md 3장). */
function WorkRow({ id, title, desc, works, countLabel }) {
  return (
    <section aria-labelledby={id}>
      <div className="works-row-head">
        <h2 id={id} className="bt-h2">
          {title}
        </h2>
        <p className="bt-muted">{desc}</p>
      </div>
      <ol className="works-row">
        {works.map((work, i) => (
          <li key={work.workId}>
            <Link className="work-card" to={`/books/${work.isbn13}`}>
              <span className={`bt-mat bt-mat-${spineColor(work.isbn13, work.title)} work-card-mat`}>
                <BookCover isbn13={work.isbn13} title={work.title} thumbnailUrl={work.thumbnailUrl} />
              </span>
              <span className="work-card-rank" aria-label={`${i + 1}위`}>
                {i + 1}
              </span>
              <span className="work-card-body">
                <span className="work-card-title">{work.title}</span>
                {work.author && <span className="work-card-author">{work.author}</span>}
                <span className="work-card-count">{countLabel(work.count)}</span>
              </span>
            </Link>
          </li>
        ))}
      </ol>
    </section>
  )
}

function SearchGuide({ onPick }) {
  return (
    <div className="bt-empty">
      <div className="bt-empty-shelf" aria-hidden="true">
        <i style={{ height: 40 }} />
        <i style={{ height: 48 }} />
        <i style={{ height: 34 }} />
      </div>
      <h2 className="bt-empty-title">어떤 책 이야기를 나눠 볼까요?</h2>
      <p className="bt-empty-desc">책을 찾아 상세 정보를 보고, 그 책의 대화방과 추천글로 이어갈 수 있습니다.</p>
      <div className="bt-row book-examples" aria-label="예시 검색어">
        {EXAMPLE_QUERIES.map((q) => (
          <button key={q} type="button" className="bt-btn bt-btn-sm" onClick={() => onPick(q)}>
            {q}
          </button>
        ))}
      </div>
    </div>
  )
}

/**
 * 검색 결과 목록. 맨 아래 표시(sentinel)가 메인 영역에 보이면 다음 페이지를 붙인다(prd.md 5장 무한 스크롤).
 * 검색 조건이 바뀌면 부모가 key를 바꿔 이 컴포넌트를 새로 만든다(이전 검색의 목록·요청이 섞이지 않게).
 */
function SearchResults({ query, target, sort, onSort }) {
  const [items, setItems] = useState([])
  const [nextPage, setNextPage] = useState(0)
  const [hasNext, setHasNext] = useState(true)
  // 첫 페이지는 화면이 열리자마자 부르므로 "불러오는 중"으로 시작한다(effect 안에서 상태를 바로 바꾸지 않게).
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const loadingRef = useRef(false)
  const abortRef = useRef(null)
  const sentinelRef = useRef(null)

  /** 한 페이지를 받아 붙인다. 상태는 응답이 온 뒤에만 바꾼다. 부르기 전에 loading을 켜는 일은 부르는 쪽이 한다. */
  const fetchPage = useCallback(
    (page) => {
      loadingRef.current = true
      const controller = new AbortController()
      abortRef.current = controller
      searchBooks({ query, target, sort, page, size: PAGE_SIZE }, { signal: controller.signal })
        .then((data) => {
          // 카카오가 페이지 사이에 같은 책을 다시 줄 수 있어 key는 페이지·순번으로 만든다.
          setItems((prev) => [...prev, ...data.items.map((book, i) => ({ ...book, key: `${page}-${i}` }))])
          setHasNext(data.hasNext && page < LAST_PAGE)
          setNextPage(page + 1)
        })
        .catch((e) => {
          // 취소한 요청은 client.js가 응답 없는 오류(NETWORK_ERROR)로 바꾸므로 signal로 구분한다.
          if (!controller.signal.aborted) setError(e)
        })
        .finally(() => {
          if (abortRef.current === controller) {
            abortRef.current = null
            loadingRef.current = false
            setLoading(false)
          }
        })
    },
    [query, target, sort],
  )

  /** 다음 페이지·다시 시도: 이미 부르는 중이면 무시하고, 오류 표시를 지운 뒤 부른다. */
  const load = useCallback(
    (page) => {
      if (loadingRef.current) return
      setLoading(true)
      setError(null)
      fetchPage(page)
    },
    [fetchPage],
  )

  // 첫 페이지. 화면을 떠나거나(StrictMode의 두 번 실행 포함) 검색이 바뀌면 진행 중인 요청을 취소한다.
  useEffect(() => {
    sentinelRef.current?.closest('.app-main')?.scrollTo({ top: 0 })
    fetchPage(0)
    return () => {
      abortRef.current?.abort()
      abortRef.current = null
      loadingRef.current = false
    }
  }, [fetchPage])

  // 맨 아래가 보이면 다음 페이지. 오류가 난 뒤에는 자동으로 다시 부르지 않고 "다시 시도" 버튼을 기다린다.
  useEffect(() => {
    const sentinel = sentinelRef.current
    if (!sentinel || !hasNext || error || items.length === 0) return undefined
    const observer = new IntersectionObserver(
      (entries) => {
        if (entries[0].isIntersecting) load(nextPage)
      },
      { root: sentinel.closest('.app-main'), rootMargin: '0px 0px 240px 0px' },
    )
    observer.observe(sentinel)
    return () => observer.disconnect()
  }, [hasNext, error, items.length, nextPage, load])

  const firstLoad = items.length === 0
  const done = !loading && !error

  return (
    <section aria-label="책 검색 결과">
      <div className="book-results-head">
        <p className="bt-muted book-results-query">
          <b>“{query}”</b> 검색 결과
        </p>
        <div className="bt-sort" role="group" aria-label="정렬">
          {SORTS.map((s) => (
            <button key={s.value} type="button" aria-pressed={sort === s.value} onClick={() => onSort(s.value)}>
              {s.label}
            </button>
          ))}
        </div>
      </div>

      {firstLoad && error ? (
        <div className="bt-empty" role="alert">
          <h2 className="bt-empty-title">검색하지 못했습니다</h2>
          <p className="bt-empty-desc">{errorMessage(error)}</p>
          {error.code !== 'INVALID_INPUT' && (
            <button type="button" className="bt-btn" onClick={() => load(0)}>
              다시 시도
            </button>
          )}
        </div>
      ) : firstLoad && done && !hasNext ? (
        <div className="bt-empty">
          <div className="bt-empty-shelf" aria-hidden="true">
            <i style={{ height: 40 }} />
            <i style={{ height: 48 }} />
            <i style={{ height: 34 }} />
          </div>
          <h2 className="bt-empty-title">찾는 책이 없습니다</h2>
          <p className="bt-empty-desc">검색어의 띄어쓰기나 철자를 확인하거나, 검색 대상을 "전체"로 바꿔 보세요.</p>
        </div>
      ) : (
        <ul className="book-results">
          {items.map((book) => (
            <li key={book.key}>
              <BookResultItem book={book} />
            </li>
          ))}
        </ul>
      )}

      <div ref={sentinelRef} aria-hidden="true" />
      {loading && (
        <div className="bt-status" role="status">
          <span className="bt-dots" aria-hidden="true">
            <i />
            <i />
            <i />
          </span>
          불러오는 중
        </div>
      )}
      {!firstLoad && error && (
        <div className="bt-status" role="alert">
          {errorMessage(error)}
          <button type="button" className="bt-btn bt-btn-sm" onClick={() => load(nextPage)}>
            다시 시도
          </button>
        </div>
      )}
      {!firstLoad && done && !hasNext && <div className="bt-status bt-end">검색 결과를 모두 보았습니다</div>}
    </section>
  )
}

/** 검색 결과 한 줄: 받침 위 표지 + 제목·사람·출판 정보·소개 앞부분. ISBN13이 없으면 상세로 갈 수 없다. */
function BookResultItem({ book }) {
  const { search } = useLocation()
  const people = formatPeople(book.authors, book.translators)
  const pub = [book.publisher, formatDate(book.publishedDate)].filter(Boolean).join(' · ')

  const body = (
    <>
      <span className={`bt-mat bt-mat-${spineColor(book.isbn13, book.title)} book-item-mat`}>
        <BookCover isbn13={book.isbn13} title={book.title} thumbnailUrl={book.thumbnailUrl} />
      </span>
      <span className="book-item-body">
        <span className="book-item-title">{book.title}</span>
        {people && <span className="book-item-meta">{people}</span>}
        {pub && <span className="book-item-meta">{pub}</span>}
        {book.description && <span className="book-item-desc">{book.description}</span>}
        {(book.inMyShelf || !book.selectable) && (
          <span className="bt-row">
            {book.inMyShelf && <span className="bt-badge bt-badge-cloth">내 서재에 있음</span>}
            {!book.selectable && <span className="bt-badge bt-badge-outline">ISBN이 없어 대화방·서재에 쓸 수 없는 책</span>}
          </span>
        )}
      </span>
    </>
  )

  if (!book.isbn13) {
    return <div className="book-item book-item-disabled">{body}</div>
  }
  return (
    // 상세의 "검색 결과로" 버튼이 이 검색(?q=…)으로 돌아올 수 있게 넘긴다.
    <Link className="book-item" to={`/books/${book.isbn13}`} state={{ fromSearch: search }}>
      {body}
    </Link>
  )
}
