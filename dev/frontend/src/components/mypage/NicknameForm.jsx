import { useId, useRef, useState } from 'react'
import { changeNickname } from '../../api/members'
import { useAuth } from '../../auth/authContext'
import { SIGNUP_MESSAGES, validateField } from '../../auth/signupRules'
import { FieldHelp } from './FieldHelp'

/**
 * 닉네임 변경 (prd.md 4.1). 규칙은 가입과 같다(signupRules).
 * 중복 확인은 따로 누르지 않고 "닉네임 변경"을 누를 때 서버가 한다(다른 회원이 쓰면 409 → 그 칸에 안내).
 * 따로 확인하면 확인과 변경 사이에 다른 사람이 가져갈 수 있어 어차피 변경 때 다시 봐야 하기 때문이다.
 * 바뀌면 저장된 내 정보를 맞춰 헤더·로그인 영역의 닉네임도 바로 바뀐다.
 */
export function NicknameForm({ nickname, onChanged }) {
  const { updateMember } = useAuth()
  const id = useId()
  const inputRef = useRef(null)
  const [value, setValue] = useState(nickname)
  const [error, setError] = useState('')
  const [done, setDone] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const unchanged = value === nickname

  async function handleSubmit(event) {
    event.preventDefault()
    if (submitting || unchanged) return
    const message = validateField('nickname', { nickname: value })
    if (message) {
      setError(message)
      inputRef.current?.focus()
      return
    }
    setSubmitting(true)
    try {
      const member = await changeNickname(value)
      updateMember(member)
      onChanged(member.nickname)
      setDone('닉네임을 바꿨습니다.')
    } catch (e) {
      if (e.code === 'DUPLICATE_NICKNAME') setError(SIGNUP_MESSAGES.nicknameTaken)
      else setError(e.errors.find((err) => err.field === 'nickname')?.message ?? e.message)
      inputRef.current?.focus()
    } finally {
      setSubmitting(false)
    }
  }

  const helpId = `${id}-help`
  return (
    <form className="mypage-form" onSubmit={handleSubmit} noValidate aria-label="닉네임 변경">
      <div className="bt-field">
        <label className="bt-label" htmlFor={`${id}-nickname`}>
          닉네임
        </label>
        <div className="bt-input-row">
          <input
            ref={inputRef}
            id={`${id}-nickname`}
            className="bt-input"
            type="text"
            autoComplete="nickname"
            value={value}
            aria-invalid={error ? 'true' : undefined}
            aria-describedby={helpId}
            onChange={(event) => {
              setValue(event.target.value)
              setError('')
              setDone('')
            }}
          />
          <button className="bt-btn bt-btn-primary" type="submit" disabled={submitting || unchanged}>
            {submitting ? '바꾸는 중' : '닉네임 변경'}
          </button>
        </div>
        <FieldHelp id={helpId} error={error} ok={done} hint="2~12자, 한글·영문·숫자. 다른 회원이 쓰는 닉네임은 쓸 수 없습니다." />
      </div>
    </form>
  )
}
