import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { fetchPosts } from '../../api/posts'
import { Pagination } from '../Pagination'
import { listSearch } from './listParams'
import { Loading, Notice } from './ListStates'
import { CATEGORY_LABELS, formatListDate } from './postFormat'
import { MemberLink } from '../MemberLink'

/**
 * 글 목록 표 + 페이지 번호 (W-08, 글 상세 아래 "보던 목록").
 *
 * @param params       주소에서 읽은 목록 조건(listParams.readListParams)
 * @param basePath     페이지 번호를 누르면 머무를 경로(/community 또는 지금 글 상세)
 * @param currentPostId 글 상세에서 보고 있는 글
 * @param emptyAction  글이 하나도 없을 때 보여 줄 버튼
 * @param refreshSeq   값이 바뀌면 같은 조건으로 조용히 다시 받는다(상세에서 조회·추천·댓글 수가 바뀐 뒤)
 */
export function PostList({ params, basePath = '/community', currentPostId, emptyAction, refreshSeq = 0 }) {
  const { view, category, searchType, keyword, size, page } = params
  const [reloadSeq, setReloadSeq] = useState(0)
  // 응답을 어느 조건의 것인지와 함께 둔다. 새 조건을 불러오는 동안에는 이전 표를 흐리게 남겨 화면이 튀지 않게 한다.
  const conditionKey = JSON.stringify([view, category, searchType, keyword, size, page])
  const requestKey = `${conditionKey}#${reloadSeq}#${refreshSeq}`
  const [result, setResult] = useState({ key: null, condition: null, data: null, error: null })
  const stale = result.key !== requestKey
  const changing = result.condition !== conditionKey // 숫자만 다시 받을 때는 흐리게 하지 않는다.

  useEffect(() => {
    const controller = new AbortController()
    fetchPosts({ view, category, searchType, keyword, size, page: page - 1 }, { signal: controller.signal })
      .then((data) => setResult({ key: requestKey, condition: conditionKey, data, error: null }))
      .catch((error) => {
        if (controller.signal.aborted) return
        setResult({ key: requestKey, condition: conditionKey, data: null, error })
      })
    return () => controller.abort()
  }, [view, category, searchType, keyword, size, page, conditionKey, requestKey])

  if (!stale && result.error) {
    return (
      <Notice alert title="글 목록을 불러오지 못했습니다" description={result.error.message}>
        <button type="button" className="bt-btn" onClick={() => setReloadSeq((n) => n + 1)}>
          다시 시도
        </button>
      </Notice>
    )
  }

  const data = result.data
  if (!data) return <Loading />

  const pageLink = (n) => `${basePath}${listSearch({ ...params, page: n })}`

  if (data.items.length === 0) {
    if (stale) return <Loading />
    if (data.totalElements > 0) {
      return (
        <Notice title="이 페이지에는 글이 없습니다" description="글이 삭제되었거나 페이지 번호가 범위를 넘었습니다.">
          <Link className="bt-btn" to={pageLink(1)}>
            첫 페이지로
          </Link>
        </Notice>
      )
    }
    if (keyword) {
      return <Notice title="검색 결과가 없습니다" description="검색어를 바꾸거나 검색 대상·말머리를 확인해 주세요." />
    }
    return (
      <Notice title="아직 글이 없습니다" description="읽은 책 이야기를 첫 글로 남겨 보세요.">
        {emptyAction}
      </Notice>
    )
  }

  return (
    <div className="post-list" aria-busy={changing}>
      <div className="post-table-wrap">
        <table className="post-table">
          <thead>
            <tr>
              <th scope="col" className="post-col-category">
                말머리
              </th>
              <th scope="col">제목</th>
              <th scope="col" className="post-col-writer">
                작성자
              </th>
              <th scope="col" className="post-col-date">
                작성일
              </th>
              <th scope="col" className="post-col-count">
                조회
              </th>
              <th scope="col" className="post-col-count">
                추천
              </th>
            </tr>
          </thead>
          <tbody>
            {data.items.map((post) => {
              const current = String(post.postId) === String(currentPostId)
              return (
                <tr key={post.postId} className={current ? 'post-row-current' : undefined}>
                  <td>
                    <span className={`bt-badge${post.category === 'RECOMMEND' ? ' bt-badge-cloth' : ''}`}>
                      {CATEGORY_LABELS[post.category]}
                    </span>
                  </td>
                  <td className="post-cell-title">
                    <Link
                      to={`/community/${post.postId}${listSearch(params)}`}
                      aria-current={current ? 'page' : undefined}
                    >
                      <span className="post-title-text">{post.title}</span>
                      {post.commentCount > 0 && (
                        <span className="post-comment-count" aria-label={`댓글 ${post.commentCount}개`}>
                          [{post.commentCount}]
                        </span>
                      )}
                    </Link>
                    <div className="post-mobile-meta">
                      <span>{CATEGORY_LABELS[post.category]}</span>
                      <MemberLink memberId={post.writerId} nickname={post.nickname} />
                      <span>{formatListDate(post.createdAt)}</span>
                      <span>조회 {post.viewCount} · 추천 {post.likeCount}</span>
                    </div>
                  </td>
                  <td className="post-cell-writer">
                    <MemberLink memberId={post.writerId} nickname={post.nickname} />
                  </td>
                  <td className="post-cell-num">{formatListDate(post.createdAt)}</td>
                  <td className="post-cell-num">{post.viewCount}</td>
                  <td className="post-cell-num">{post.likeCount}</td>
                </tr>
              )
            })}
          </tbody>
        </table>
      </div>
      <div className="post-pages">
        <Pagination page={data.page + 1} totalPages={data.totalPages} makeLink={pageLink} />
      </div>
    </div>
  )
}
