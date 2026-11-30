import { useEffect, useId, useRef, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { createPost, fetchPost, updatePost } from '../api/posts'
import { BookPicker } from '../components/community/BookPicker'
import { Loading, Notice } from '../components/community/ListStates'
import { CATEGORY_LABELS } from '../components/community/postFormat'
import { useToast } from '../components/toastContext'

const TITLE_MAX = 100
const CONTENT_MAX = 10000
const EMPTY = { category: 'GENERAL', title: '', content: '', book: null }

/**
 * 커뮤니티 글쓰기 W-10 (prd.md 4.7, api-spec.md 7장). 회원 전용(router의 RequireMember).
 * /community/write는 새 글, /community/:postId/edit는 내 글 수정. 책추천이면 책을 골라야 등록된다.
 */
export function PostWritePage() {
  const { postId } = useParams()
  return postId ? <EditPost key={postId} postId={postId} /> : <PostForm key="new" initial={EMPTY} />
}

/** 수정할 글을 불러온 뒤 폼을 연다. 내 글이 아니면 폼을 열지 않는다(권한 검사는 서버도 한다). */
function EditPost({ postId }) {
  const [reloadSeq, setReloadSeq] = useState(0)
  const [result, setResult] = useState({ post: null, error: null })
  const { post, error } = result

  useEffect(() => {
    const controller = new AbortController()
    fetchPost(postId, { signal: controller.signal })
      .then((data) => setResult({ post: data, error: null }))
      .catch((e) => {
        if (!controller.signal.aborted) setResult({ post: null, error: e })
      })
    return () => controller.abort()
  }, [postId, reloadSeq])

  if (error) {
    const notFound = error.code === 'NOT_FOUND' || error.code === 'INVALID_INPUT'
    return (
      <Notice
        alert
        title={notFound ? '글을 찾을 수 없습니다' : '글을 불러오지 못했습니다'}
        description={notFound ? '삭제되었거나 주소가 잘못된 글입니다.' : error.message}
      >
        {notFound ? (
          <Link className="bt-btn" to="/community">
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

  if (!post.mine) {
    return (
      <Notice alert title="수정할 수 없는 글입니다" description="내가 쓴 글만 수정할 수 있습니다.">
        <Link className="bt-btn" to={`/community/${post.postId}`}>
          글 보기
        </Link>
      </Notice>
    )
  }

  return (
    <PostForm
      postId={post.postId}
      initial={{ category: post.category, title: post.title, content: post.content, book: post.book }}
    />
  )
}

/** 서버 오류를 칸별 문구와 폼 전체 문구로 나눈다. */
function serverErrors(error) {
  if (error.code === 'ISBN13_REQUIRED') return { fields: { book: '추천할 책을 골라 주세요.' }, form: '' }
  if (error.code === 'INVALID_INPUT' && error.errors.length > 0) {
    const fields = {}
    for (const { field, message } of error.errors) fields[field === 'isbn13' ? 'book' : field] = message
    return { fields, form: '' }
  }
  if (error.code === 'FORBIDDEN') return { fields: {}, form: '내가 쓴 글만 수정할 수 있습니다.' }
  return { fields: {}, form: error.message }
}

function PostForm({ postId, initial }) {
  const editing = postId != null
  const navigate = useNavigate()
  const { showToast } = useToast()
  const id = useId()
  const [values, setValues] = useState(initial)
  const [errors, setErrors] = useState({})
  const [formError, setFormError] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const titleRef = useRef(null)
  const contentRef = useRef(null)
  const recommend = values.category === 'RECOMMEND'

  function change(name, value) {
    setValues((v) => ({ ...v, [name]: value }))
    setErrors((e) => ({ ...e, [name]: undefined }))
    setFormError('')
  }

  async function submit(event) {
    event.preventDefault()
    if (submitting) return
    const found = {}
    if (recommend && !values.book) found.book = '추천할 책을 골라 주세요.'
    if (!values.title.trim()) found.title = '제목을 입력해 주세요.'
    if (!values.content.trim()) found.content = '내용을 입력해 주세요.'
    setErrors(found)
    if (Object.keys(found).length > 0) {
      if (!found.book) (found.title ? titleRef : contentRef).current?.focus()
      return
    }
    setSubmitting(true)
    setFormError('')
    const request = {
      category: values.category,
      title: values.title,
      content: values.content,
      isbn13: recommend ? values.book.isbn13 : undefined,
    }
    try {
      const saved = editing ? await updatePost(postId, request) : await createPost(request)
      showToast(editing ? '글을 수정했습니다.' : '글을 등록했습니다.')
      // 뒤로 가기가 다 쓴 폼으로 돌아오지 않게 현재 기록을 바꾼다.
      navigate(`/community/${saved.postId}`, { replace: true })
    } catch (e) {
      const mapped = serverErrors(e)
      setErrors(mapped.fields)
      setFormError(mapped.form)
      setSubmitting(false)
    }
  }

  const fieldError = (name) =>
    errors[name] && (
      <p id={`${id}-${name}-error`} className="bt-help bt-help-error" role="alert">
        {errors[name]}
      </p>
    )
  const invalid = (name) => ({
    'aria-invalid': errors[name] ? 'true' : undefined,
    'aria-describedby': errors[name] ? `${id}-${name}-error` : undefined,
  })

  return (
    <>
      <div className="page-head">
        <h1 className="bt-h1">{editing ? '글 수정' : '글쓰기'}</h1>
      </div>
      <form className="post-form" onSubmit={submit} noValidate>
        <div className="bt-field">
          <span className="bt-label" id={`${id}-category`}>
            말머리
          </span>
          <div className="bt-sort" role="group" aria-labelledby={`${id}-category`}>
            {Object.entries(CATEGORY_LABELS).map(([value, label]) => (
              <button
                key={value}
                type="button"
                aria-pressed={values.category === value}
                onClick={() => change('category', value)}
              >
                {label}
              </button>
            ))}
          </div>
          {fieldError('category')}
        </div>

        {recommend && (
          <div className="bt-field">
            <span className="bt-label">추천할 책</span>
            <BookPicker
              book={values.book}
              onPick={(book) => change('book', book)}
              error={errors.book}
              errorId={`${id}-book-error`}
            />
            {fieldError('book')}
          </div>
        )}

        <div className="bt-field">
          <label className="bt-label" htmlFor={`${id}-title`}>
            제목
          </label>
          <input
            ref={titleRef}
            id={`${id}-title`}
            className="bt-input"
            maxLength={TITLE_MAX}
            placeholder="제목을 입력해 주세요"
            value={values.title}
            onChange={(e) => change('title', e.target.value)}
            {...invalid('title')}
          />
          {fieldError('title')}
        </div>

        <div className="bt-field">
          <label className="bt-label" htmlFor={`${id}-content`}>
            내용
          </label>
          <textarea
            ref={contentRef}
            id={`${id}-content`}
            className="bt-input post-textarea"
            maxLength={CONTENT_MAX}
            placeholder={recommend ? '이 책을 추천하는 이유를 적어 주세요' : '내용을 입력해 주세요'}
            value={values.content}
            onChange={(e) => change('content', e.target.value)}
            {...invalid('content')}
          />
          <span className="post-length">
            {values.content.length.toLocaleString('ko-KR')}/{CONTENT_MAX.toLocaleString('ko-KR')}
          </span>
          {fieldError('content')}
        </div>

        {formError && (
          <p className="bt-help bt-help-error" role="alert">
            {formError}
          </p>
        )}
        <div className="post-form-foot">
          <Link className="bt-btn" to={editing ? `/community/${postId}` : '/community'}>
            취소
          </Link>
          <button type="submit" className="bt-btn bt-btn-primary" disabled={submitting}>
            {submitting ? '저장하는 중' : editing ? '수정하기' : '등록하기'}
          </button>
        </div>
      </form>
    </>
  )
}
