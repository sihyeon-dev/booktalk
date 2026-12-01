import { Flag } from 'lucide-react'
import { useState } from 'react'
import { useAuth } from '../../auth/authContext'
import { ReportModal } from './ReportModal'
import '../../styles/report.css'

const REPORT_LOGIN = '신고하려면 로그인해 주세요.'

/**
 * "신고" 버튼 + 신고 팝업 W-07 (prd.md 4.8). 대화방·게시글·댓글에서 같은 부품을 쓴다.
 * 비회원이 누르면 팝업 대신 로그인 안내를 띄운다(회원만 신고).
 * className으로 놓이는 자리의 버튼 모양을 정하고, icon이 false면 깃발 아이콘을 뺀다.
 */
export function ReportButton({ targetType, targetId, targetLabel, className = 'bt-btn bt-btn-quiet', icon = true }) {
  const { isMember, requireLogin } = useAuth()
  const [open, setOpen] = useState(false)

  function click() {
    if (!isMember) {
      requireLogin(REPORT_LOGIN)
      return
    }
    setOpen(true)
  }

  return (
    <>
      <button type="button" className={className} onClick={click}>
        {icon && <Flag className="bt-icon" aria-hidden="true" />}
        신고
      </button>
      {open && (
        <ReportModal
          targetType={targetType}
          targetId={targetId}
          targetLabel={targetLabel}
          onClose={() => setOpen(false)}
        />
      )}
    </>
  )
}
