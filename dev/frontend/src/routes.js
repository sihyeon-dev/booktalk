// 회원 전용 화면 경로 (prd.md 3장, /rooms/{id}는 대화방 채팅 화면). 가드는 router.jsx에서 감싸고, 로그아웃 시 홈으로 옮길지 판단할 때 쓴다.
// /shelf는 내 서재(회원 전용), /shelves는 서재 탐색·다른 사람 서재(누구나)라 앞부분만으로 비교하지 않는다.
const MEMBER_ONLY_PATHS = ['/shelf', '/mypage', '/admin', '/rooms']

// 글쓰기·글 수정은 누구나 보는 /community 아래에 있어 따로 비교한다.
const COMMUNITY_MEMBER_PATH = /^\/community\/(write|[^/]+\/edit)\/?$/

export function isMemberOnlyPath(pathname) {
  if (COMMUNITY_MEMBER_PATH.test(pathname)) return true
  return MEMBER_ONLY_PATHS.some((path) => pathname === path || pathname.startsWith(`${path}/`))
}
