import { Check, CircleAlert } from 'lucide-react'

/** 입력칸 아래 도움말: 오류(빨강) > 완료(초록) > 안내(회색) 순서로 하나만 보여 준다(회원가입 폼과 같은 모양). */
export function FieldHelp({ id, error, ok, hint }) {
  if (error) {
    return (
      <p className="bt-help bt-help-error" id={id} role="alert">
        <CircleAlert className="bt-icon" aria-hidden="true" />
        {error}
      </p>
    )
  }
  if (ok) {
    return (
      <p className="bt-help bt-help-ok" id={id} role="status">
        <Check className="bt-icon" aria-hidden="true" />
        {ok}
      </p>
    )
  }
  return hint ? (
    <p className="bt-help" id={id}>
      {hint}
    </p>
  ) : null
}
