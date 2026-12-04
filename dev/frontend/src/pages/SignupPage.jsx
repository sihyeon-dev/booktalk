import { CircleAlert } from 'lucide-react'
import { useId, useRef, useState } from 'react'
import { useNavigate } from 'react-router'
import { signup } from '../api/auth'
import { LOGIN_MESSAGES, useAuth } from '../auth/authContext'
import { SIGNUP_MESSAGES, validateField } from '../auth/signupRules'

const FIELDS = [
  { name: 'email', label: '아이디', type: 'text', autoComplete: 'username' },
  { name: 'nickname', label: '닉네임', type: 'text', autoComplete: 'nickname' },
  { name: 'password', label: '비밀번호', type: 'password', autoComplete: 'new-password' },
]

export function SignupPage() {
  const navigate = useNavigate()
  const { requireLogin } = useAuth()
  const id = useId()
  const [errors, setErrors] = useState({})
  const [formError, setFormError] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const formRef = useRef(null)

  function showFieldErrors(nextErrors) {
    setErrors(nextErrors)
    const first = FIELDS.find(({ name }) => nextErrors[name])
    if (first) formRef.current?.elements.namedItem(first.name)?.focus()
  }

  function handleChange(event) {
    const { name } = event.target
    setErrors((previous) => ({ ...previous, [name]: '' }))
    setFormError('')
  }

  async function handleSubmit(event) {
    event.preventDefault()
    if (submitting) return
    setFormError('')

    const values = Object.fromEntries(new FormData(event.currentTarget))
    const validationErrors = {}
    for (const { name } of FIELDS) {
      const message = validateField(name, values)
      if (message) validationErrors[name] = message
    }
    showFieldErrors(validationErrors)
    if (Object.keys(validationErrors).length) return

    const email = values.email.trim()
    setSubmitting(true)
    try {
      await signup({ ...values, email })
      navigate('/')
      requireLogin(LOGIN_MESSAGES.signupDone, '/', { email })
    } catch (error) {
      const fieldErrors = {}
      if (error.code === 'DUPLICATE_EMAIL') {
        fieldErrors.email = SIGNUP_MESSAGES.emailTaken
      } else if (error.code === 'DUPLICATE_NICKNAME') {
        fieldErrors.nickname = SIGNUP_MESSAGES.nicknameTaken
      } else if (error.code === 'INVALID_INPUT') {
        for (const { field, message } of error.errors) {
          if (FIELDS.some(({ name }) => name === field) && !fieldErrors[field]) {
            fieldErrors[field] = message
          }
        }
      }
      if (Object.keys(fieldErrors).length) showFieldErrors(fieldErrors)
      else setFormError(error.message)
    } finally {
      setSubmitting(false)
    }
  }

  function goLogin() {
    navigate('/')
    requireLogin(LOGIN_MESSAGES.signin, '/')
  }

  return (
    <>
      <div className="page-head">
        <h1 className="bt-h1">회원가입</h1>
        <p className="bt-lead">가입하면 대화방에 참여하고 내 서재를 꾸밀 수 있습니다.</p>
      </div>
      <form ref={formRef} className="bt-panel signup-form" onSubmit={handleSubmit} noValidate aria-label="회원가입">
        {FIELDS.map(({ name, label, type, autoComplete }) => (
          <div className="bt-field" key={name}>
            <label className="bt-label" htmlFor={`${id}-${name}`}>
              {label}
            </label>
            <input
              id={`${id}-${name}`}
              name={name}
              className="bt-input"
              type={type}
              autoComplete={autoComplete}
              autoCapitalize={name === 'email' ? 'none' : undefined}
              readOnly={submitting}
              required
              onChange={handleChange}
              aria-invalid={errors[name] ? 'true' : undefined}
              aria-describedby={errors[name] ? `${id}-${name}-help` : undefined}
            />
            {errors[name] && (
              <p className="bt-help bt-help-error" id={`${id}-${name}-help`} role="alert">
                <CircleAlert className="bt-icon" aria-hidden="true" />
                {errors[name]}
              </p>
            )}
          </div>
        ))}
        {formError && (
          <p className="bt-help bt-help-error" role="alert">
            <CircleAlert className="bt-icon" aria-hidden="true" />
            {formError}
          </p>
        )}
        <button className="bt-btn bt-btn-primary bt-btn-block" type="submit" disabled={submitting}>
          {submitting ? '가입하는 중' : '가입하기'}
        </button>
        <div className="bt-panel-links">
          <button className="signup-login-link" type="button" onClick={goLogin}>
            이미 회원이면 로그인하기
          </button>
        </div>
      </form>
    </>
  )
}
