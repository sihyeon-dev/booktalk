import { useId, useRef, useState } from 'react'
import { changePassword } from '../../api/members'
import { SIGNUP_MESSAGES, validateField } from '../../auth/signupRules'
import { useToast } from '../toastContext'
import { FieldHelp } from './FieldHelp'

const FIELDS = ['currentPassword', 'newPassword', 'newPasswordConfirm']
const EMPTY = { currentPassword: '', newPassword: '', newPasswordConfirm: '' }
const LABELS = { currentPassword: '현재 비밀번호', newPassword: '새 비밀번호', newPasswordConfirm: '새 비밀번호 확인' }

/** 새 비밀번호 규칙은 가입과 같다(signupRules의 password·passwordConfirm 검사를 칸 이름만 바꿔 쓴다). */
function validate(name, values) {
  switch (name) {
    case 'currentPassword':
      return values.currentPassword ? '' : SIGNUP_MESSAGES.required
    case 'newPassword':
      return validateField('password', { password: values.newPassword })
    case 'newPasswordConfirm':
      return validateField('passwordConfirm', {
        password: values.newPassword,
        passwordConfirm: values.newPasswordConfirm,
      })
    default:
      return ''
  }
}

/**
 * 비밀번호 변경 (prd.md 4.1). 바꾸지 않으려면 비워 두면 된다(이 폼을 보내지 않음).
 * 현재 비밀번호가 틀리면 서버는 400 INVALID_INPUT을 errors 없이 보내므로 그 문구를 현재 비밀번호 칸에 붙인다.
 * 바꿔도 지금 로그인은 그대로 유지된다(토큰 재발급 없음, api-spec.md 1.2).
 */
export function PasswordForm() {
  const id = useId()
  const { showToast } = useToast()
  const [values, setValues] = useState(EMPTY)
  const [errors, setErrors] = useState(EMPTY)
  const [submitting, setSubmitting] = useState(false)
  const refs = {
    currentPassword: useRef(null),
    newPassword: useRef(null),
    newPasswordConfirm: useRef(null),
  }

  function focusFirst(nextErrors) {
    const first = FIELDS.find((name) => nextErrors[name])
    if (first) refs[first].current?.focus()
  }

  function handleChange(event) {
    const { name, value } = event.target
    const next = { ...values, [name]: value }
    setValues(next)
    setErrors((prev) => {
      const updated = { ...prev }
      if (prev[name] && !validate(name, next)) updated[name] = ''
      if (name === 'newPassword' && prev.newPasswordConfirm && !validate('newPasswordConfirm', next)) {
        updated.newPasswordConfirm = ''
      }
      return updated
    })
  }

  function handleBlur(event) {
    const { name } = event.target
    if (!values[name]) return // 빈칸은 보낼 때만 알린다(비밀번호를 안 바꾸는 사람을 막지 않게)
    setErrors((prev) => ({ ...prev, [name]: validate(name, values) }))
  }

  async function handleSubmit(event) {
    event.preventDefault()
    if (submitting) return
    const nextErrors = { ...EMPTY }
    for (const name of FIELDS) nextErrors[name] = validate(name, values)
    setErrors(nextErrors)
    if (FIELDS.some((name) => nextErrors[name])) {
      focusFirst(nextErrors)
      return
    }
    setSubmitting(true)
    try {
      await changePassword(values)
      setValues(EMPTY)
      showToast('비밀번호를 바꿨습니다.', 'done')
    } catch (e) {
      const serverErrors = { ...EMPTY }
      if (e.code === 'INVALID_INPUT' && e.errors.some((err) => FIELDS.includes(err.field))) {
        for (const err of e.errors) {
          if (FIELDS.includes(err.field) && !serverErrors[err.field]) serverErrors[err.field] = err.message
        }
      } else if (e.code === 'INVALID_INPUT') {
        serverErrors.currentPassword = e.message // 현재 비밀번호가 틀림
      } else {
        showToast(e.message, 'error')
        return
      }
      setErrors(serverErrors)
      focusFirst(serverErrors)
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <form className="bt-panel mypage-panel mypage-form" onSubmit={handleSubmit} noValidate aria-label="비밀번호 변경">
      <h3 className="bt-panel-title">비밀번호 변경</h3>
      {FIELDS.map((name) => (
        <div className="bt-field" key={name}>
          <label className="bt-label" htmlFor={`${id}-${name}`}>
            {LABELS[name]}
          </label>
          <input
            ref={refs[name]}
            id={`${id}-${name}`}
            name={name}
            className="bt-input"
            type="password"
            autoComplete={name === 'currentPassword' ? 'current-password' : 'new-password'}
            value={values[name]}
            aria-invalid={errors[name] ? 'true' : undefined}
            aria-describedby={`${id}-${name}-help`}
            onChange={handleChange}
            onBlur={handleBlur}
          />
          <FieldHelp
            id={`${id}-${name}-help`}
            error={errors[name]}
            hint={name === 'newPassword' ? '8~20자, 영문과 숫자를 모두 포함' : ''}
          />
        </div>
      ))}
      <button className="bt-btn bt-btn-primary" type="submit" disabled={submitting}>
        {submitting ? '바꾸는 중' : '비밀번호 변경'}
      </button>
    </form>
  )
}
