import { ArrowLeft, ThumbsUp } from 'lucide-react'
import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router'
import { deleteAdminPost } from '../api/admin'
import { deletePost, fetchPost, likePost } from '../api/posts'
import { useAuth } from '../auth/authContext'
import { AsideExtra } from '../components/AsideExtra'
import { BookCover } from '../components/BookCover'
import { spineColor } from '../components/bookFormat'
import { CommentSection } from '../components/community/CommentSection'
import { listSearch, readListParams } from '../components/community/listParams'
import { Loading, Notice } from '../components/community/ListStates'
import { CATEGORY_LABELS, formatDateTime } from '../components/community/postFormat'
import { PostList } from '../components/community/PostList'
import { PostWorkRooms } from '../components/community/PostWorkRooms'
import { ConfirmDialog } from '../components/ConfirmDialog'
import { ReportButton } from '../components/report/ReportButton'
import { useToast } from '../components/toastContext'
import { MemberLink } from '../components/MemberLink'

/**
 * 커뮤니티 글 상세 W-09 (prd.md 4.7, api-spec.md 7장).
 * 글 → 댓글 → 보던 목록. 목록 조건은 주소에 남아 있어 "목록으로"와 아래 목록이 같은 조건을 쓴다.
 */
export function PostDetailPage() {
  const { postId } = useParams()
  const [searchParams] = useSearchParams()
  const params = readListParams(searchParams)
  const search = listSearch(params)
  const topRef = useRef(null)
  // 글의 조회·추천·댓글 수가 바뀌면 아래 목록도 다시 받아 같은 숫자를 보여 준다.
  const [listSeq, setListSeq] = useState(0)
  const refreshList = useCallback(() => setListSeq((n) => n + 1), [])

  // 아래 목록에서 다른 글을 누르면 새 글의 맨 위부터 보여 준다.
  useEffect(() => {
    topRef.current?.closest('.app-main')?.scrollTo({ top: 0 })
  }, [postId])

  return (
    <div ref={topRef}>
      <Link className="bt-btn bt-btn-quiet bt-btn-sm book-back" to={`/community${search}`}>
        <ArrowLeft className="bt-icon" aria-hidden="true" />
        목록으로
      </Link>
      {/* 글이 바뀌면 글·댓글의 상태를 새로 시작한다 */}
      <PostBody key={postId} postId={postId} listPath={`/community${search}`} onCountChange={refreshList} />
      {params.view !== 'NOTICE' && (
        <section className="post-more" aria-label="보던 목록">
          <h2 className="bt-h2">{params.view === 'POPULAR' ? '인기글' : '전체글'}</h2>
          <PostList params={params} basePath={`/community/${postId}`} currentPostId={postId} refreshSeq={listSeq} />
        </section>
      )}
    </div>
  )
}

function PostBody({ postId, listPath, onCountChange }) {
  const [reloadSeq, setReloadSeq] = useState(0)
  const [result, setResult] = useState({ post: null, error: null })
  const { post, error } = result

  useEffect(() => {
    // 상세를 부르면 조회 수가 오른다. 개발 모드가 effect를 두 번 실행해도 첫 요청은 보내기 전에 취소된다.
    const controller = new AbortController()
    fetchPost(postId, { signal: controller.signal })
      .then((data) => {
        setResult({ post: data, error: null })
        onCountChange() // 조회 수가 올랐다.
      })
      .catch((e) => {
        if (!controller.signal.aborted) setResult({ post: null, error: e })
      })
    return () => controller.abort()
  }, [postId, reloadSeq, onCountChange])

  if (error) {
    const notFound = error.code === 'NOT_FOUND' || error.code === 'INVALID_INPUT'
    return (
      <Notice
        alert
        title={notFound ? '글을 찾을 수 없습니다' : '글을 불러오지 못했습니다'}
        description={notFound ? '삭제되었거나 주소가 잘못된 글입니다.' : error.message}
      >
        {notFound ? (
          <Link className="bt-btn" to={listPath}>
            목록으로
          </Link>
        ) : (
          <button
            type="button"
            className="bt-btn"
            onClick={() => {
              setResult({ post: null, error: null })
              setReloadSeq((n) => n + 1)
            }}
          >
            다시 시도
          </button>
        )}
      </Notice>
    )
  }

  if (!post) return <Loading />

  return (
    <>
      <PostArticle
        post={post}
        listPath={listPath}
        onLiked={(change) => {
          setResult((r) => ({ ...r, post: { ...r.post, ...change } }))
          onCountChange()
        }}
      />
      <CommentSection postId={post.postId} onCountChange={onCountChange} />
      {post.book && (
        <AsideExtra>
          <PostWorkRooms key={post.book.workId} book={post.book} />
        </AsideExtra>
      )}
    </>
  )
}

function PostArticle({ post, listPath, onLiked }) {
  const { isMember, isAdmin, requireLogin } = useAuth()
  // 관리자가 남의 글을 지울 때는 관리자 API로 지운다. 그 글의 대기 중 신고도 함께 처리된다(api-spec.md 9장).
  // 버튼을 보일지만 여기서 정하고, 권한은 서버가 확인한다.
  const adminDelete = isAdmin && !post.mine
  const { showToast } = useToast()
  const navigate = useNavigate()
  const [liking, setLiking] = useState(false)
  const [confirming, setConfirming] = useState(false)
  const [deleting, setDeleting] = useState(false)
  const edited = post.updatedAt !== post.createdAt

  async function like() {
    if (!isMember) {
      requireLogin('추천하려면 로그인해 주세요.')
      return
    }
    if (post.liked) {
      showToast('이미 추천했습니다.')
      return
    }
    if (liking) return
    setLiking(true)
    try {
      onLiked(await likePost(post.postId))
      showToast('추천했습니다.')
    } catch (e) {
      // 다른 창에서 이미 추천한 경우: 버튼만 "추천함"으로 맞춘다.
      if (e.code === 'ALREADY_LIKED') onLiked({ liked: true })
      showToast(e.message, 'error')
    } finally {
      setLiking(false)
    }
  }

  async function remove() {
    setDeleting(true)
    try {
      if (adminDelete) await deleteAdminPost(post.postId)
      else await deletePost(post.postId)
      showToast(adminDelete ? '관리자 권한으로 글을 삭제했습니다.' : '글을 삭제했습니다.')
      navigate(listPath, { replace: true })
    } catch (e) {
      showToast(e.message, 'error')
      setDeleting(false)
      setConfirming(false)
    }
  }

  return (
    <article className="post-card">
      <header className="post-head">
        <div className="bt-row">
          <span className={`bt-badge${post.category === 'RECOMMEND' ? ' bt-badge-cloth' : ''}`}>
            {CATEGORY_LABELS[post.category]}
          </span>
        </div>
        <h1 className="bt-h1 post-title">{post.title}</h1>
        <div className="post-meta">
          <b>
            <MemberLink memberId={post.writer.memberId} nickname={post.writer.nickname} />
          </b>
          <span>
            {formatDateTime(post.createdAt)}
            {edited && ' (수정됨)'}
          </span>
          <span>조회 {post.viewCount}</span>
          <span>추천 {post.likeCount}</span>
          {post.mine && (
            <span className="post-owner-actions">
              <Link className="bt-btn bt-btn-sm" to={`/community/${post.postId}/edit`}>
                수정
              </Link>
              <button type="button" className="bt-btn bt-btn-danger bt-btn-sm" onClick={() => setConfirming(true)}>
                삭제
              </button>
            </span>
          )}
        </div>
      </header>

      {post.book && (
        <Link className="post-book" to={`/books/${post.book.isbn13}`}>
          <span className={`bt-mat bt-mat-${spineColor(post.book.isbn13, post.book.title)} post-book-mat`}>
            <BookCover isbn13={post.book.isbn13} title={post.book.title} thumbnailUrl={post.book.thumbnailUrl} />
          </span>
          <span className="post-book-body">
            <span className="post-book-label">추천한 책</span>
            <span className="post-book-title">{post.book.title}</span>
            <span className="post-book-more">책 상세 보기</span>
          </span>
        </Link>
      )}

      {/* 본문은 글자 그대로 보여 준다(줄바꿈 유지). HTML로 해석하지 않는다(api-spec.md 1.2) */}
      <div className="post-content">{post.content}</div>

      <div className="post-actions">
        <button
          type="button"
          className={`bt-btn${post.liked ? ' post-liked' : ''}`}
          aria-pressed={post.liked}
          disabled={liking}
          onClick={like}
        >
          <ThumbsUp className="bt-icon" aria-hidden="true" />
          {post.liked ? '추천함' : '추천'} {post.likeCount}
        </button>
        {!post.mine && !adminDelete && (
          <ReportButton targetType="POST" targetId={post.postId} targetLabel={post.title} />
        )}
        {adminDelete && (
          <button type="button" className="bt-btn bt-btn-danger" onClick={() => setConfirming(true)}>
            관리자 삭제
          </button>
        )}
      </div>

      {confirming && (
        <ConfirmDialog
          title={adminDelete ? '이 글을 관리자 권한으로 삭제할까요?' : '글을 삭제할까요?'}
          description={
            adminDelete
              ? '삭제한 글과 댓글은 다시 볼 수 없고, 이 글에 들어온 대기 중 신고도 처리 완료가 됩니다.'
              : '삭제한 글과 댓글은 다시 볼 수 없습니다.'
          }
          confirmLabel="삭제하기"
          busy={deleting}
          onConfirm={remove}
          onCancel={() => setConfirming(false)}
        />
      )}
    </article>
  )
}
