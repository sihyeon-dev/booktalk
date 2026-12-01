import { useCallback } from 'react'
import { Link } from 'react-router'
import { fetchWorkPosts } from '../../api/posts'
import { useSliceList } from '../../chat/useSliceList'
import { Loading, Notice } from './ListStates'
import { formatListDate } from './postFormat'

const PAGE_SIZE = 5

/**
 * 책 상세 W-04의 "추천글": 이 작품(어느 판본이든)의 책추천 글을 최신순으로 5개씩, "더 보기"로 이어서 (api-spec.md 3장).
 * workId가 없는 책(우리 DB에 없는 책)은 부르는 쪽이 이 목록 대신 빈 상태를 보여 준다.
 */
export function WorkPostList({ workId }) {
  const fetchPage = useCallback(
    (page, signal) => fetchWorkPosts(workId, { page, size: PAGE_SIZE }, { signal }),
    [workId],
  )
  const { items, hasNext, loading, error, loadMore, retry } = useSliceList(fetchPage)

  if (items.length === 0 && !loading && !error) {
    return <Notice title="아직 추천글이 없습니다" description="커뮤니티에서 책추천 말머리로 이 책을 처음 추천해 보세요." />
  }
  return (
    <>
      {items.length > 0 && (
        <ul className="work-posts">
          {items.map((post) => (
            <li key={post.postId}>
              <Link className="work-post" to={`/community/${post.postId}`}>
                <span className="work-post-title">
                  {post.title}
                  {post.commentCount > 0 && (
                    <span className="post-comment-count" aria-label={`댓글 ${post.commentCount}개`}>
                      [{post.commentCount}]
                    </span>
                  )}
                </span>
                <span className="work-post-meta">
                  {post.nickname} · {formatListDate(post.createdAt)} · 추천 {post.likeCount}
                </span>
              </Link>
            </li>
          ))}
        </ul>
      )}
      {loading && <Loading />}
      {error && (
        <div className="bt-status" role="alert">
          {error.message}
          <button type="button" className="bt-btn bt-btn-sm" onClick={retry}>
            다시 시도
          </button>
        </div>
      )}
      {!loading && !error && hasNext && (
        <div className="room-more">
          <button type="button" className="bt-btn bt-btn-sm" onClick={loadMore}>
            추천글 더 보기
          </button>
        </div>
      )}
    </>
  )
}
