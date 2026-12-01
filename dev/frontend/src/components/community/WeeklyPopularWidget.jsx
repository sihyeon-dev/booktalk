import { Heart } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { fetchWeeklyPopular } from '../../api/posts'

const WIDGET_SIZE = 5 // prd.md 4.7 "이번 주 인기글" 5개

/**
 * 커뮤니티 오른쪽 "이번 주 인기글" (prd.md 4.7, api-spec.md 7장). 최근 7일 안에 쓴 글 중 추천이 많은 글.
 * 커뮤니티 오른쪽 영역에는 이 위젯뿐이라 비어 있어도 숨기지 않고 안내 문구를 둔다.
 */
export function WeeklyPopularWidget() {
  const [state, setState] = useState({ posts: null, error: null })
  const [reloadSeq, setReloadSeq] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    fetchWeeklyPopular({ size: WIDGET_SIZE }, { signal: controller.signal })
      .then((posts) => setState({ posts, error: null }))
      .catch((error) => {
        if (!controller.signal.aborted) setState({ posts: null, error })
      })
    return () => controller.abort()
  }, [reloadSeq])

  const { posts, error } = state

  return (
    <section className="bt-panel" aria-labelledby="weekly-popular-title">
      <h2 id="weekly-popular-title" className="bt-panel-title">
        이번 주 인기글
      </h2>
      {error ? (
        <div className="weekly-status" role="alert">
          <p className="aside-text">인기글을 불러오지 못했습니다.</p>
          <button type="button" className="bt-btn bt-btn-sm" onClick={() => setReloadSeq((n) => n + 1)}>
            다시 시도
          </button>
        </div>
      ) : posts === null ? (
        <p className="aside-text" role="status">
          불러오는 중
        </p>
      ) : posts.length === 0 ? (
        <p className="aside-text">이번 주에 추천받은 글이 아직 없습니다. 좋은 글에 추천을 눌러 주세요.</p>
      ) : (
        <ol className="weekly-list">
          {posts.map((post, index) => (
            <li key={post.postId} className="weekly-item">
              <span className="weekly-rank" aria-hidden="true">
                {index + 1}
              </span>
              <Link className="weekly-link" to={`/community/${post.postId}`}>
                <span className="weekly-title">{post.title}</span>
                <span className="weekly-meta">
                  {post.nickname}
                  <span className="weekly-likes" aria-label={`추천 ${post.likeCount}`}>
                    <Heart className="bt-icon" aria-hidden="true" />
                    {post.likeCount}
                  </span>
                </span>
              </Link>
            </li>
          ))}
        </ol>
      )}
    </section>
  )
}
