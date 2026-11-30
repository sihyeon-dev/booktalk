// 회원가입 입력 규칙 (api-spec.md 2장). 백엔드 SignupRules와 정규식·문구를 같게 둔다.
// 서버가 최종 판정하고, 여기 검사는 서버에 보내기 전에 바로 알려 주기 위한 것이다.

export const EMAIL_MAX = 100
// 서버(@Email)보다 조금 엄격하다: 도메인에 점이 없는 주소(a@localhost)는 프론트에서 막는다.
// 반대로 프론트를 통과했는데 서버가 거절하면 서버 errors를 그 칸에 그대로 보여 준다.
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
const NICKNAME_PATTERN = /^[가-힣A-Za-z0-9]{2,12}$/
const PASSWORD_PATTERN = /^(?=.*[A-Za-z])(?=.*\d)\S{8,20}$/

export const SIGNUP_MESSAGES = {
  required: '필수 입력입니다.',
  emailFormat: '이메일 형식이 아닙니다.',
  emailSize: '이메일은 100자 이하입니다.',
  nickname: '닉네임은 2~12자의 한글·영문·숫자만 쓸 수 있습니다.',
  password: '비밀번호는 8~20자이며 영문과 숫자를 모두 포함해야 합니다.',
  passwordConfirm: '비밀번호가 일치하지 않습니다.',
  emailTaken: '이미 가입된 이메일입니다.',
  nicknameTaken: '이미 사용 중인 닉네임입니다.',
  emailAvailable: '사용할 수 있는 이메일입니다.',
  nicknameAvailable: '사용할 수 있는 닉네임입니다.',
  emailNotChecked: '이메일 중복 확인을 해 주세요.',
  nicknameNotChecked: '닉네임 중복 확인을 해 주세요.',
}

/** 칸 하나를 검사해 오류 문구를 돌려준다. 맞으면 ''. 이메일은 앞뒤 공백을 뺀 값으로 본다. */
export function validateField(name, values) {
  const value = values[name] ?? ''
  switch (name) {
    case 'email': {
      const email = value.trim()
      if (!email) return SIGNUP_MESSAGES.required
      if (email.length > EMAIL_MAX) return SIGNUP_MESSAGES.emailSize
      return EMAIL_PATTERN.test(email) ? '' : SIGNUP_MESSAGES.emailFormat
    }
    case 'nickname':
      if (!value) return SIGNUP_MESSAGES.required
      return NICKNAME_PATTERN.test(value) ? '' : SIGNUP_MESSAGES.nickname
    case 'password':
      if (!value) return SIGNUP_MESSAGES.required
      return PASSWORD_PATTERN.test(value) ? '' : SIGNUP_MESSAGES.password
    case 'passwordConfirm':
      if (!value) return SIGNUP_MESSAGES.required
      return value === values.password ? '' : SIGNUP_MESSAGES.passwordConfirm
    default:
      return ''
  }
}
