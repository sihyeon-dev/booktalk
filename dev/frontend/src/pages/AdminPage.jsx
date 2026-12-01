import { useSearchParams } from 'react-router'
import { AdminContentsTab } from '../components/admin/AdminContentsTab'
import { AdminMembersTab } from '../components/admin/AdminMembersTab'
import { AdminReportsTab } from '../components/admin/AdminReportsTab'
import { AdminRoomsTab } from '../components/admin/AdminRoomsTab'
import { PagePlaceholder } from '../components/PagePlaceholder'
import '../styles/admin.css'

const TABS = [
  { key: 'reports', label: '신고 처리' },
  { key: 'members', label: '회원' },
  { key: 'contents', label: '게시글·댓글' },
  { key: 'rooms', label: '대화방' },
  { key: 'notices', label: '공지' },
]

/**
 * 관리자 페이지 W-18 (prd.md 4.8, 관리자 전용 — router.jsx의 RequireAdmin).
 * 탭은 주소의 ?tab=으로 기억해 새로고침·뒤로 가기에도 남는다. 기본 탭은 신고 처리.
 */
export function AdminPage() {
  const [params, setParams] = useSearchParams()
  const tab = TABS.some((t) => t.key === params.get('tab')) ? params.get('tab') : 'reports'

  return (
    <>
      <div className="page-head">
        <h1 className="bt-h1">관리자 페이지</h1>
      </div>
      <div className="bt-switch admin-tabs" role="tablist" aria-label="관리 항목">
        {TABS.map((t) => (
          <button
            key={t.key}
            type="button"
            role="tab"
            aria-selected={tab === t.key}
            aria-pressed={tab === t.key}
            onClick={() => setParams(t.key === 'reports' ? {} : { tab: t.key })}
          >
            {t.label}
          </button>
        ))}
      </div>
      <div role="tabpanel" className="admin-panel">
        {tab === 'reports' && <AdminReportsTab />}
        {tab === 'members' && <AdminMembersTab />}
        {tab === 'contents' && <AdminContentsTab />}
        {tab === 'rooms' && <AdminRoomsTab />}
        {tab === 'notices' && (
          <PagePlaceholder
            title="공지 관리는 준비 중입니다"
            description="공지 작성·수정·삭제는 다음 작업에서 연결합니다. 지금 올라간 공지는 홈 공지사항에서 볼 수 있습니다."
          />
        )}
      </div>
    </>
  )
}
