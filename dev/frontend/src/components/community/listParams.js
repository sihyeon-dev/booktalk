// 커뮤니티 목록 조건은 주소(?view=&category=&searchType=&keyword=&size=&page=)에 둔다.
// 글 상세도 같은 조건을 주소에 들고 가서, 아래에 보던 목록을 그대로 보여 주고 "목록으로" 돌아간다(prd.md 4.7).
// 주소의 page는 사람이 읽는 번호(1부터)이고, API에는 0부터로 바꿔 보낸다.

export const VIEWS = [
  { value: 'ALL', label: '전체글' },
  { value: 'POPULAR', label: '인기글' },
  { value: 'NOTICE', label: '공지' }, // 게시글이 아니라 공지 API(api-spec.md 8장, display=COMMUNITY). NoticeList가 그린다.
]
export const CATEGORIES = [
  { value: '', label: '전체' },
  { value: 'GENERAL', label: '일반' },
  { value: 'RECOMMEND', label: '책추천' },
]
export const SEARCH_TYPES = [
  { value: 'TITLE_CONTENT', label: '제목+내용' },
  { value: 'TITLE', label: '제목' },
  { value: 'WRITER', label: '작성자' },
]
export const SIZES = [15, 30, 50]
export const KEYWORD_MAX = 100
const LAST_PAGE = 100001 // API page 0~100000

const DEFAULTS = { view: 'ALL', category: '', searchType: 'TITLE_CONTENT', keyword: '', size: 15, page: 1 }

function pick(options, value, fallback) {
  return options.some((o) => o.value === value) ? value : fallback
}

/** 주소의 값을 읽는다. 없거나 틀린 값은 기본값. */
export function readListParams(searchParams) {
  const size = Number(searchParams.get('size'))
  const page = Number(searchParams.get('page'))
  return {
    view: pick(VIEWS, searchParams.get('view'), DEFAULTS.view),
    category: pick(CATEGORIES, searchParams.get('category'), DEFAULTS.category),
    searchType: pick(SEARCH_TYPES, searchParams.get('searchType'), DEFAULTS.searchType),
    keyword: (searchParams.get('keyword') ?? '').trim().slice(0, KEYWORD_MAX),
    size: SIZES.includes(size) ? size : DEFAULTS.size,
    page: Number.isInteger(page) && page >= 1 && page <= LAST_PAGE ? page : DEFAULTS.page,
  }
}

/** 조건 → "?view=POPULAR&page=2" (기본값은 빼서 주소를 짧게). 모두 기본값이면 "". */
export function listSearch(params) {
  const query = new URLSearchParams()
  for (const [key, fallback] of Object.entries(DEFAULTS)) {
    // 검색어가 없으면 검색 대상은 의미가 없다.
    if (key === 'searchType' && !params.keyword) continue
    if (params[key] !== fallback) query.set(key, String(params[key]))
  }
  const text = query.toString()
  return text ? `?${text}` : ''
}
