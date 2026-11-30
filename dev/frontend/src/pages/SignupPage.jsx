import { Check, CircleAlert } from 'lucide-react'
import { useId, useRef, useState } from 'react'
import { useNavigate } from 'react-router'
import * as authApi from '../api/auth'
import { LOGIN_MESSAGES, useAuth } from '../auth/authContext'
import { SIGNUP_MESSAGES, validateField } from '../auth/signupRules'

/**
 * 회원가입 W-02 (prd.md 4.1·5장, api-spec.md 2장). 회원가입 레이아웃(가운데 폼) 안에 그린다.
 *
 * - 칸 오류는 칸을 벗어날 때와 제출할 때 보여 준다. 입력 중에는 오류를 지우기만 한다.
 *   한글은 조합 중에 자모 상태로 들어와 글자마다 검사하면 닉네임 칸이 계속 빨갛게 깜빡이기 때문이다.
 * - 이메일·닉네임은 중복 확인을 통과한 값과 지금 값이 같아야 가입할 수 있다. 값을 고치면 확인이 풀린다.
 * - 서버 오류(400 errors, 409 중복)는 해당 칸에 붙인다. 가입하면 홈으로 가서 로그인 영역을 강조한다.
 */

const FIELDS = ['email', 'nickname', 'password', 'passwordConfirm']
const CHECK_FIELDS = {
  email: {
    request: authApi.checkEmail,
    taken: SIGNUP_MESSAGES.emailTaken,
    available: SIGNUP_MESSAGES.emailAvailable,
    notChecked: SIGNUP_MESSAGES.emailNotChecked,
  },
  nickname: {
    request: authApi.checkNickname,
    taken: SIGNUP_MESSAGES.nicknameTaken,
    available: SIGNUP_MESSAGES.nicknameAvailable,
    notChecked: SIGNUP_MESSAGES.nicknameNotChecked,
  },
}

/** 서버에 보내고 중복 확인 결과와 비교하는 값. 이메일만 앞뒤 공백을 뺀다(닉네임은 공백 자체가 규칙 위반). */
function normalize(name, value) {
  return name === 'email' ? value.trim() : value
}

const EMPTY = { email: '', nickname: '', password: '', passwordConfirm: '' }

export function SignupPage() {
  const navigate = useNavigate()
  const { requireLogin } = useAuth()
  const id = useId()
  const [values, setValues] = useState(EMPTY)
  const [errors, setErrors] = useState(EMPTY)
  // 중복 확인 상태: { email: { value, status: 'checking' | 'available' } | null, nickname: ... }
  const [checks, setChecks] = useState({ email: null, nickname: null })
  const [formError, setFormError] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const refs = {
    email: useRef(null),
    nickname: useRef(null),
    password: useRef(null),
    passwordConfirm: useRef(null),
  }
  // 늦게 도착한 중복 확인 응답을 버리기 위해 지금 입력값을 렌더와 상관없이 읽는다(handleChange에서 갱신).
  const latest = useRef(EMPTY)

  /** 확인 결과가 지금 값에 대한 것일 때만 상태를 돌려준다. */
  function checkStatus(name) {
    const check = checks[name]
    return check && check.value === normalize(name, values[name]) ? check.status : null
  }

  function setFieldError(name, message) {
    setErrors((prev) => ({ ...prev, [name]: message }))
  }

  function handleChange(event) {
    const { name, value } = event.target
    const next = { ...values, [name]: value }
    latest.current = next
    setValues(next)
    setFormError('')
    // 입력 중에는 새 오류를 띄우지 않고, 고쳐져 규칙에 맞으면 오류만 지운다.
    setErrors((prev) => {
      const updated = { ...prev }
      if (prev[name] && !validateField(name, next)) updated[name] = ''
      // 비밀번호를 고쳐 확인 칸과 같아지면 확인 칸 오류도 지운다.
      if (name === 'password' && prev.passwordConfirm && !validateField('passwordConfirm', next)) {
        updated.passwordConfirm = ''
      }
      return updated
    })
  }

  function handleBlur(event) {
    const { name } = event.target
    // 중복 확인을 이미 통과한 값이면 "이미 가입된 이메일" 같은 서버 결과를 덮어쓰지 않도록 형식만 본다.
    const message = validateField(name, values)
    if (message || !CHECK_FIELDS[name]) {
      setFieldError(name, message)
    } else if (errors[name] && errors[name] !== CHECK_FIELDS[name].taken) {
      setFieldError(name, '')
    }
    // 확인 칸을 먼저 채운 뒤 비밀번호를 고치면 확인 칸도 다시 본다.
    if (name === 'password' && values.passwordConfirm) {
      setFieldError('passwordConfirm', validateField('passwordConfirm', values))
    }
  }

  async function handleCheck(name) {
    const config = CHECK_FIELDS[name]
    const formatError = validateField(name, values)
    if (formatError) {
      setFieldError(name, formatError)
      refs[name].current?.focus()
      return
    }
    const value = normalize(name, values[name])
    setChecks((prev) => ({ ...prev, [name]: { value, status: 'checking' } }))
    setFieldError(name, '')
    const isCurrent = () => normalize(name, latest.current[name]) === value
    try {
      const { available } = await config.request(value)
      if (!isCurrent()) return
      setChecks((prev) => ({ ...prev, [name]: available ? { value, status: 'available' } : null }))
      if (!available) setFieldError(name, config.taken)
    } catch (e) {
      if (!isCurrent()) return
      setChecks((prev) => ({ ...prev, [name]: null }))
      // 형식 오류(400)면 서버 문구를, 서버에 못 닿았으면 연결 오류 문구를 그 칸에 보여 준다.
      const fieldError = e.errors?.find((err) => err.field === name)
      setFieldError(name, fieldError?.message ?? e.message)
    }
  }

  function focusFirstError(nextErrors) {
    const first = FIELDS.find((name) => nextErrors[name])
    if (first) refs[first].current?.focus()
  }

  async function handleSubmit(event) {
    event.preventDefault()
    if (submitting) return
    setFormError('')

    const nextErrors = { ...EMPTY }
    for (const name of FIELDS) nextErrors[name] = validateField(name, values)
    for (const name of Object.keys(CHECK_FIELDS)) {
      if (!nextErrors[name] && checkStatus(name) !== 'available') {
        // 확인 결과가 "이미 있음"이면 그 문구를 그대로 두고, 확인을 안 했으면 확인을 요청한다.
        nextErrors[name] = errors[name] === CHECK_FIELDS[name].taken ? errors[name] : CHECK_FIELDS[name].notChecked
      }
    }
    setErrors(nextErrors)
    if (FIELDS.some((name) => nextErrors[name])) {
      focusFirstError(nextErrors)
      return
    }

    setSubmitting(true)
    const email = normalize('email', values.email)
    try {
      await authApi.signup({ ...values, email })
      // 가입해도 토큰은 없다. 홈으로 가서 로그인 영역을 강조하고 이메일을 채워 둔다(prd.md 5장).
      navigate('/')
      requireLogin(LOGIN_MESSAGES.signupDone, '/', { email })
    } catch (e) {
      setSubmitting(false)
      const serverErrors = { ...EMPTY }
      if (e.code === 'DUPLICATE_EMAIL' || e.code === 'DUPLICATE_NICKNAME') {
        // 확인 뒤 다른 사람이 먼저 같은 값으로 가입한 경우
        const name = e.code === 'DUPLICATE_EMAIL' ? 'email' : 'nickname'
        serverErrors[name] = CHECK_FIELDS[name].taken
        setChecks((prev) => ({ ...prev, [name]: null }))
      } else if (e.code === 'INVALID_INPUT' && e.errors.some((err) => FIELDS.includes(err.field))) {
        for (const err of e.errors) {
          if (FIELDS.includes(err.field) && !serverErrors[err.field]) serverErrors[err.field] = err.message
        }
      } else {
        setFormError(e.message)
        return
      }
      setErrors(serverErrors)
      focusFirstError(serverErrors)
    }
  }

  function goLogin() {
    navigate('/')
    requireLogin(LOGIN_MESSAGES.signin, '/')
  }

  function fieldProps(name) {
    const errorId = `${id}-${name}-help`
    return {
      ref: refs[name],
      id: `${id}-${name}`,
      name,
      className: 'bt-input',
      value: values[name],
      onChange: handleChange,
      onBlur: handleBlur,
      'aria-invalid': errors[name] ? 'true' : undefined,
      'aria-describedby': errorId,
    }
  }

  function renderHelp(name, hint) {
    const helpId = `${id}-${name}-help`
    if (errors[name]) {
      return (
        <p className="bt-help bt-help-error" id={helpId} role="alert">
          <CircleAlert className="bt-icon" aria-hidden="true" />
          {errors[name]}
        </p>
      )
    }
    const status = CHECK_FIELDS[name] ? checkStatus(name) : null
    if (status === 'available') {
      return (
        <p className="bt-help bt-help-ok" id={helpId} role="status">
          <Check className="bt-icon" aria-hidden="true" />
          {CHECK_FIELDS[name].available}
        </p>
      )
    }
    return hint ? (
      <p className="bt-help" id={helpId}>
        {hint}
      </p>
    ) : null
  }

  function renderCheckButton(name) {
    const checking = checkStatus(name) === 'checking'
    return (
      <button
        className="bt-btn"
        type="button"
        onClick={() => handleCheck(name)}
        disabled={checking || submitting}
      >
        {checking ? '확인하는 중' : '중복 확인'}
      </button>
    )
  }

  return (
    <>
      <div className="page-head">
        <h1 className="bt-h1">회원가입</h1>
        <p className="bt-lead">가입하면 대화방에 참여하고 내 서재를 꾸밀 수 있습니다.</p>
      </div>
      <form className="bt-panel signup-form" onSubmit={handleSubmit} noValidate aria-label="회원가입">
        <div className="bt-field">
          <label className="bt-label" htmlFor={`${id}-email`}>
            이메일
          </label>
          <div className="bt-input-row">
            <input {...fieldProps('email')} type="email" autoComplete="email" placeholder="you@example.com" />
            {renderCheckButton('email')}
          </div>
          {renderHelp('email')}
        </div>

        <div className="bt-field">
          <label className="bt-label" htmlFor={`${id}-nickname`}>
            닉네임
          </label>
          <div className="bt-input-row">
            <input {...fieldProps('nickname')} type="text" autoComplete="nickname" />
            {renderCheckButton('nickname')}
          </div>
          {renderHelp('nickname', '2~12자, 한글·영문·숫자')}
        </div>

        <div className="bt-field">
          <label className="bt-label" htmlFor={`${id}-password`}>
            비밀번호
          </label>
          <input {...fieldProps('password')} type="password" autoComplete="new-password" />
          {renderHelp('password', '8~20자, 영문과 숫자를 모두 포함')}
        </div>

        <div className="bt-field">
          <label className="bt-label" htmlFor={`${id}-passwordConfirm`}>
            비밀번호 확인
          </label>
          <input {...fieldProps('passwordConfirm')} type="password" autoComplete="new-password" />
          {renderHelp('passwordConfirm')}
        </div>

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
