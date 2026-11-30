// 로그인 정보 보관 (api-spec.md 1.2: 토큰은 localStorage, 12시간, 재발급 없음).
// 토큰 외에 로그인 응답의 회원 요약(memberId·nickname·role)과 만료 시각도 함께 둔다.
// 새로고침 직후 서버 응답을 기다리지 않고 로그인 영역·가드를 바로 그릴 수 있게 하기 위해서다(dev-setup.md 5장).

const TOKEN_KEY = 'booktalk.accessToken'
const MEMBER_KEY = 'booktalk.member'
const EXPIRES_AT_KEY = 'booktalk.expiresAt'

function safeGet(key) {
  try {
    return localStorage.getItem(key)
  } catch {
    return null
  }
}

function safeSet(key, value) {
  try {
    localStorage.setItem(key, value)
  } catch {
    // 저장소를 쓸 수 없는 환경(사생활 보호 모드 등)이면 이번 탭에서만 로그인 상태를 유지한다.
  }
}

function pickMember(member) {
  if (!member) return null
  return { memberId: member.memberId, nickname: member.nickname, role: member.role }
}

export function getToken() {
  return safeGet(TOKEN_KEY)
}

/** 저장된 로그인 정보. 없거나 만료됐거나 모양이 깨졌으면 지우고 null. */
export function loadSession() {
  const accessToken = safeGet(TOKEN_KEY)
  const expiresAt = Number(safeGet(EXPIRES_AT_KEY))
  let member = null
  try {
    member = JSON.parse(safeGet(MEMBER_KEY) ?? 'null')
  } catch {
    member = null
  }
  if (!accessToken || !member || !expiresAt || expiresAt <= Date.now()) {
    clearSession()
    return null
  }
  return { accessToken, member: pickMember(member), expiresAt }
}

/** 로그인 응답 { accessToken, expiresIn, member }를 저장하고 세션 객체를 돌려준다. */
export function saveSession({ accessToken, expiresIn, member }) {
  const session = {
    accessToken,
    member: pickMember(member),
    expiresAt: Date.now() + expiresIn * 1000,
  }
  safeSet(TOKEN_KEY, session.accessToken)
  safeSet(MEMBER_KEY, JSON.stringify(session.member))
  safeSet(EXPIRES_AT_KEY, String(session.expiresAt))
  return session
}

/** 내 정보 API 응답으로 회원 요약만 갱신한다(토큰·만료 시각은 그대로). */
export function saveMember(member) {
  const picked = pickMember(member)
  safeSet(MEMBER_KEY, JSON.stringify(picked))
  return picked
}

export function clearSession() {
  try {
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(MEMBER_KEY)
    localStorage.removeItem(EXPIRES_AT_KEY)
  } catch {
    // 지울 저장소가 없으면 할 일도 없다.
  }
}
