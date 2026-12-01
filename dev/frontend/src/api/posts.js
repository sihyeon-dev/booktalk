import { api } from './client'

// 커뮤니티 API (api-spec.md 7장)

/**
 * 글 목록 (페이지 번호 방식) → { items, page, size, totalElements, totalPages }
 * page는 0부터. category·keyword는 비어 있으면 보내지 않는다.
 */
export async function fetchPosts({ view, category, searchType, keyword, page, size }, { signal } = {}) {
  const params = { view, page, size }
  if (category) params.category = category
  if (keyword) {
    params.keyword = keyword
    params.searchType = searchType
  }
  const { data } = await api.get('/api/posts', { params, signal })
  return data
}

/** 글 상세. 부를 때마다 조회 수가 1 오른다. */
export async function fetchPost(postId, { signal } = {}) {
  const { data } = await api.get(`/api/posts/${encodeURIComponent(postId)}`, { signal })
  return data
}

/** 작성 → { postId }. isbn13은 책추천일 때만 보낸다. */
export async function createPost({ category, title, content, isbn13 }) {
  const { data } = await api.post('/api/posts', { category, title, content, isbn13 })
  return data
}

/** 수정(모든 칸을 보냄) → { postId } */
export async function updatePost(postId, { category, title, content, isbn13 }) {
  const { data } = await api.patch(`/api/posts/${encodeURIComponent(postId)}`, { category, title, content, isbn13 })
  return data
}

export async function deletePost(postId) {
  await api.delete(`/api/posts/${encodeURIComponent(postId)}`)
}

/** 추천 → { likeCount, liked }. 이미 추천했으면 409 ALREADY_LIKED. */
export async function likePost(postId) {
  const { data } = await api.post(`/api/posts/${encodeURIComponent(postId)}/like`)
  return data
}

/** 댓글 전부(오래된 순) → [{ commentId, writer, content, createdAt, updatedAt, deleted, mine }] */
export async function fetchComments(postId, { signal } = {}) {
  const { data } = await api.get(`/api/posts/${encodeURIComponent(postId)}/comments`, { signal })
  return data
}

export async function createComment(postId, content) {
  const { data } = await api.post(`/api/posts/${encodeURIComponent(postId)}/comments`, { content })
  return data
}

export async function updateComment(commentId, content) {
  const { data } = await api.patch(`/api/comments/${commentId}`, { content })
  return data
}

export async function deleteComment(commentId) {
  await api.delete(`/api/comments/${commentId}`)
}

/** 이번 주 인기글(최근 7일, 추천 수 순, 추천 0개 제외) → [{ postId, category, title, nickname, commentCount, likeCount, viewCount, createdAt }] */
export async function fetchWeeklyPopular({ size = 5 } = {}, { signal } = {}) {
  const { data } = await api.get('/api/posts/weekly-popular', { params: { size }, signal })
  return data
}

/** 이 작품의 추천글(최신순, 무한 스크롤) → { items, page, size, hasNext }. 항목은 글 목록과 같다. */
export async function fetchWorkPosts(workId, { page = 0, size = 20 } = {}, { signal } = {}) {
  const { data } = await api.get(`/api/works/${encodeURIComponent(workId)}/posts`, { params: { page, size }, signal })
  return data
}
