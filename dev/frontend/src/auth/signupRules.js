// 회원가입·내 정보 수정에 쓰는 입력 규칙. 최종 판정은 서버에서 한다.
const EMAIL_MAX = 100
const NICKNAME_MAX = 20
const PASSWORD_MAX_BYTES = 72

export const SIGNUP_MESSAGES = {
  required: '필수 입력입니다.',
  emailSize: '아이디는 100자 이하입니다.',
  nicknameSize: '닉네임은 20자 이하입니다.',
  passwordSize: '비밀번호는 UTF-8 기준 72바이트 이하입니다.',
  passwordConfirm: '비밀번호가 일치하지 않습니다.',
  emailTaken: '이미 사용 중인 아이디입니다.',
  nicknameTaken: '이미 사용 중인 닉네임입니다.',
}

/** 칸 하나를 검사해 오류 문구를 돌려준다. 아이디는 앞뒤 공백을 뺀 값으로 본다. */
export function validateField(name, values) {
  const value = values[name] ?? ''
  switch (name) {
    case 'email': {
      const email = value.trim()
      if (!email) return SIGNUP_MESSAGES.required
      return email.length <= EMAIL_MAX ? '' : SIGNUP_MESSAGES.emailSize
    }
    case 'nickname':
      if (!value.trim()) return SIGNUP_MESSAGES.required
      return value.length <= NICKNAME_MAX ? '' : SIGNUP_MESSAGES.nicknameSize
    case 'password':
      if (!value.trim()) return SIGNUP_MESSAGES.required
      return new TextEncoder().encode(value).length <= PASSWORD_MAX_BYTES ? '' : SIGNUP_MESSAGES.passwordSize
    case 'passwordConfirm':
      if (!value.trim()) return SIGNUP_MESSAGES.required
      return value === values.password ? '' : SIGNUP_MESSAGES.passwordConfirm
    default:
      return ''
  }
}
