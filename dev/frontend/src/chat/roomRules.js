// 대화방 입력 규칙 (api-spec.md 4.1·4.2). 서버 검증과 같은 값으로 맞춘다.

export const TITLE_MAX = 30
export const TAGS_MAX = 3
export const TAG_MAX = 10
export const MEMBERS_MIN = 2
export const MEMBERS_MAX = 100
export const MEMBERS_DEFAULT = 30
export const MESSAGE_MAX = 1000
export const KEYWORD_MAX = 50

const TAG_PATTERN = /^#?[^\s#]{1,10}$/

export function validateTitle(title) {
  const t = title.trim()
  if (!t) return '방 제목을 입력해 주세요.'
  if (t.length > TITLE_MAX) return `방 제목은 ${TITLE_MAX}자 이하입니다.`
  return null
}

/** 새로 넣을 태그 하나. 앞의 # 하나는 떼고 돌려준다. 틀리면 { error }. */
export function normalizeTag(raw, tags) {
  const text = raw.trim()
  if (!text) return { error: null }
  if (!TAG_PATTERN.test(text)) return { error: `태그는 공백·# 없이 ${TAG_MAX}자 이하입니다.` }
  const name = text.startsWith('#') ? text.slice(1) : text
  if (tags.includes(name)) return { error: '이미 넣은 태그입니다.' }
  if (tags.length >= TAGS_MAX) return { error: `태그는 최대 ${TAGS_MAX}개입니다.` }
  return { name }
}

export function validateMaxMembers(value) {
  const n = Number(value)
  if (!Number.isInteger(n) || n < MEMBERS_MIN || n > MEMBERS_MAX) {
    return `최대 인원은 ${MEMBERS_MIN}~${MEMBERS_MAX}명입니다.`
  }
  return null
}

/** 한글 조합 중 Enter는 무시한다(조합이 끝나기 전 글자가 보내지거나 남는 문제). */
export function isComposingEnter(event) {
  return event.nativeEvent.isComposing || event.keyCode === 229
}

/** "2026-12-01T11:40:09.6855851" → "11:40". 소수 자릿수가 일정하지 않아 Date로 바꾸지 않는다. */
export function formatTime(dateTime) {
  return dateTime ? dateTime.slice(11, 16) : ''
}

/** "2026-12-01T11:40:09" → "12월 1일" (날짜 구분선) */
export function formatDay(dateTime) {
  if (!dateTime) return ''
  const [, month, day] = dateTime.slice(0, 10).split('-')
  return `${Number(month)}월 ${Number(day)}일`
}
