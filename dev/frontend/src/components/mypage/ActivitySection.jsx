import { ArrowRight } from 'lucide-react'
import { useCallback } from 'react'
import { Link, useSearchParams } from 'react-router'
import { listMyComments, listMyPosts } from '../../api/members'
import { useAdminList } from '../admin/useAdminList'
import { CATEGORY_LABELS, formatListDate } from '../community/postFormat'
import { Pagination } from '../Pagination'

const TABS = [
  { key: 'posts', label: '내가 쓴 글' },
  { key: 'comments', label: '내 댓글' },
]

/** 주소의 page(1부터)를 읽는다. 숫자가 아니거나 범위를 벗어나면 1 */
function readPage(params) {
  const page = Number(params.get('page'))
  return Number.isInteger(page) && page >= 1 && page <= 100001 ? page : 1
}

/**
 * 활동 내역 (prd.md 4.1): 내가 쓴 글 / 내 댓글 / 참여한 대화방. 목록은 페이지 번호 방식(15개씩).
 * "참여한 대화방"은 같은 목록을 두 곳에서 관리하지 않도록 홈의 "내 대화방" 상태(/?scope=MINE)로 보낸다.
 */
export function ActivitySection() {
  const [params] = useSearchParams()
  const tab = TABS.some((t) => t.key === params.get('tab')) ? params.get('tab') : 'posts'
  const page = readPage(params)

  const fetcher = useCallback(
    (signal) => (tab === 'posts' ? listMyPosts : listMyComments)({ page: page - 1 }, { signal }),
    [tab, page],
  )
  // 관리자 표와 같은 불러오기 규칙(조건이 바뀌면 이전 요청 취소, 새 결과가 올 때까지 이전 결과 유지)을 그대로 쓴다.
  const { data, error, loading } = useAdminList(fetcher)
  // 탭·페이지를 바꾼 직후에는 이전 결과가 남아 있으므로 불러오는 동안에는 목록을 그리지 않는다(아래 !loading).
  const items = data?.items ?? []

  const makeLink = (n) => `/mypage?${new URLSearchParams({ ...(tab === 'posts' ? {} : { tab }), ...(n > 1 ? { page: n } : {}) })}`

  return (
    <section className="mypage-section" aria-labelledby="mypage-activity-title">
      <h2 className="bt-h2 mypage-section-title" id="mypage-activity-title">
        활동 내역
      </h2>
      <nav className="bt-switch mypage-tabs" aria-label="활동 내역">
        {TABS.map((t) => (
          <Link
            key={t.key}
            className="mypage-tab"
            to={t.key === 'posts' ? '/mypage' : `/mypage?tab=${t.key}`}
            aria-current={tab === t.key ? 'page' : undefined}
          >
            {t.label}
          </Link>
        ))}
        <Link className="mypage-tab" to="/?scope=MINE">
          참여한 대화방
          <ArrowRight className="bt-icon" aria-hidden="true" />
        </Link>
      </nav>

      {data && !loading && items.length > 0 && (
        <ul className="mypage-list">
          {tab === 'posts'
            ? items.map((post) => (
                <li key={post.postId} className="mypage-row">
                  <div className="mypage-row-main">
                    <span className={`bt-badge${post.category === 'RECOMMEND' ? ' bt-badge-cloth' : ''}`}>
                      {CATEGORY_LABELS[post.category] ?? post.category}
                    </span>
                    <Link className="mypage-row-title" to={`/community/${post.postId}`}>
                      {post.title}
                    </Link>
                  </div>
                  <div className="bt-muted mypage-row-meta">
                    <span>댓글 {post.commentCount}</span>
                    <span>추천 {post.likeCount}</span>
                    <span>조회 {post.viewCount}</span>
                    <time dateTime={post.createdAt}>{formatListDate(post.createdAt)}</time>
                  </div>
                </li>
              ))
            : items.map((comment) => (
                <li key={comment.commentId} className="mypage-row">
                  <p className="mypage-comment">{comment.content}</p>
                  <div className="bt-muted mypage-row-meta">
                    <Link className="mypage-row-post" to={`/community/${comment.postId}`}>
                      글: {comment.postTitle}
                    </Link>
                    <time dateTime={comment.createdAt}>{formatListDate(comment.createdAt)}</time>
                  </div>
                </li>
              ))}
        </ul>
      )}

      {error && (
        <p className="bt-status" role="alert">
          {error.message}
        </p>
      )}
      {loading && (
        <p className="bt-status" role="status">
          불러오는 중
        </p>
      )}
      {data && !loading && !error && items.length === 0 && (
        <div className="mypage-empty">
          <p className="bt-muted">
            {page > 1
              ? '이 페이지에는 항목이 없습니다.'
              : tab === 'posts'
                ? '아직 쓴 글이 없습니다.'
                : '아직 단 댓글이 없습니다.'}
          </p>
          <Link className="bt-btn bt-btn-sm" to={page > 1 ? makeLink(1) : '/community'}>
            {page > 1 ? '첫 페이지로' : '커뮤니티 둘러보기'}
          </Link>
        </div>
      )}

      {data && !loading && (
        <Pagination page={page} totalPages={data.totalPages} makeLink={makeLink} />
      )}
    </section>
  )
}
