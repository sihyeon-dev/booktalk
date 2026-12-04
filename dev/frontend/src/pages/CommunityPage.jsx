import { PenLine, Search } from 'lucide-react'
import { useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router'
import { useAuth } from '../auth/authContext'
import { AsideExtra } from '../components/AsideExtra'
import { CATEGORIES, KEYWORD_MAX, listSearch, readListParams, SEARCH_TYPES, SIZES, VIEWS } from '../components/community/listParams'
import { NoticeList, PinnedNotices } from '../components/community/NoticeList'
import { PostList } from '../components/community/PostList'
import { WeeklyPopularWidget } from '../components/community/WeeklyPopularWidget'

/**
 * 커뮤니티 목록 W-08 (prd.md 4.7, api-spec.md 7장). 누구나 볼 수 있고 글쓰기는 회원만.
 * 위에서부터 "전체글 / 인기글 / 공지" 전환, 말머리·보기 개수, 검색, 글 표, 페이지 번호.
 * 오른쪽 영역에 "이번 주 인기글"(⑦). "공지" 탭과 전체글 맨 위 고정 공지는 공지 API(display=COMMUNITY)를 쓴다.
 */
export function CommunityPage() {
  const [searchParams] = useSearchParams()
  const navigate = useNavigate()
  const { isMember, requireLogin } = useAuth()
  const params = readListParams(searchParams)
  const notice = params.view === 'NOTICE'

  /** 조건을 바꾸면 첫 페이지부터 다시 본다. */
  const change = (next) => navigate(`/community${listSearch({ ...params, ...next, page: 1 })}`)

  function write() {
    if (!isMember) {
      requireLogin('글을 쓰려면 로그인해 주세요.')
      return
    }
    navigate('/community/write')
  }

  const writeButton = (
    <button type="button" className="bt-btn bt-btn-primary" onClick={write}>
      <PenLine className="bt-icon" aria-hidden="true" />
      글쓰기
    </button>
  )

  return (
    <>
      <div className="page-head compact-list-head">
        <div className="community-title-row">
          <h1 className="bt-h1">커뮤니티</h1>
          {writeButton}
        </div>
        <div className="bt-switch" role="group" aria-label="목록 전환">
          {VIEWS.map((v) => (
            <button
              key={v.value}
              type="button"
              aria-pressed={params.view === v.value}
              onClick={() => change({ view: v.value })}
            >
              {v.label}
            </button>
          ))}
        </div>
      </div>

      {notice ? (
        <NoticeList params={params} />
      ) : (
        <>
          <div className="community-toolbar">
            <div className="bt-sort" role="group" aria-label="말머리">
              {CATEGORIES.map((c) => (
                <button
                  key={c.value}
                  type="button"
                  aria-pressed={params.category === c.value}
                  onClick={() => change({ category: c.value })}
                >
                  {c.label}
                </button>
              ))}
            </div>
            <select
              className="bt-input community-select"
              aria-label="보기 개수"
              value={params.size}
              onChange={(e) => change({ size: Number(e.target.value) })}
            >
              {SIZES.map((size) => (
                <option key={size} value={size}>
                  {size}개씩 보기
                </option>
              ))}
            </select>
          </div>
          {/* 주소의 검색 조건이 바뀌면(뒤로 가기 등) 입력칸도 그 값으로 다시 채운다 */}
          <SearchForm
            key={`${params.searchType}|${params.keyword}`}
            searchType={params.searchType}
            keyword={params.keyword}
            onSearch={change}
          />
          {/* 공지는 맨 위 고정(prd.md 4.7): 검색하지 않은 전체글 첫 페이지에서만 보여 준다 */}
          {params.view === 'ALL' && !params.keyword && params.page === 1 && <PinnedNotices />}
          <PostList params={params} emptyAction={writeButton} />
        </>
      )}
      <AsideExtra>
        <WeeklyPopularWidget />
      </AsideExtra>
    </>
  )
}

/** 검색어를 비우고 검색하면 검색을 푼다. */
function SearchForm({ searchType, keyword, onSearch }) {
  const [type, setType] = useState(searchType)
  const [text, setText] = useState(keyword)

  function submit(event) {
    event.preventDefault()
    onSearch({ searchType: type, keyword: text.trim() })
  }

  return (
    <form className="community-search" role="search" onSubmit={submit}>
      <select
        className="bt-input community-select"
        aria-label="검색 대상"
        value={type}
        onChange={(e) => setType(e.target.value)}
      >
        {SEARCH_TYPES.map((t) => (
          <option key={t.value} value={t.value}>
            {t.label}
          </option>
        ))}
      </select>
      <input
        className="bt-input"
        type="search"
        aria-label="글 검색어"
        placeholder="게시글 검색"
        maxLength={KEYWORD_MAX}
        value={text}
        onChange={(e) => setText(e.target.value)}
      />
      <button type="submit" className="bt-btn">
        <Search className="bt-icon" aria-hidden="true" />
        검색
      </button>
      {keyword && (
        <button type="button" className="bt-btn bt-btn-quiet" onClick={() => onSearch({ keyword: '' })}>
          검색 해제
        </button>
      )}
    </form>
  )
}
