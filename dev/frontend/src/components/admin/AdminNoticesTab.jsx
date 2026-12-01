import { Plus } from 'lucide-react'
import { useCallback, useState } from 'react'
import { deleteNotice } from '../../api/admin'
import { fetchNotice, listNotices } from '../../api/notices'
import { ConfirmDialog } from '../ConfirmDialog'
import { useToast } from '../toastContext'
import { AdminNoticeForm } from './AdminNoticeForm'
import { AdminListStatus, AdminPagination } from './adminParts'
import { DISPLAY_OPTIONS, formatDateTime } from './adminFormat'
import { useAdminList } from './useAdminList'

const PAGE_SIZE = 20
const DISPLAY_LABEL = Object.fromEntries(DISPLAY_OPTIONS.map((option) => [option.value, option.label]))

/**
 * 공지 탭 (prd.md 4.8, api-spec.md 9장): 공지 목록(최신순), 작성·수정 팝업, 삭제.
 * 목록·상세는 누구나 쓰는 공지 API(8장)를 노출 위치 없이 불러 전체를 보여 준다.
 * 수정은 목록에 본문이 없어 상세를 먼저 불러온 뒤 팝업을 연다.
 */
export function AdminNoticesTab() {
  const { showToast } = useToast()
  const [page, setPage] = useState(0)
  const [form, setForm] = useState(null) // null | { notice: null(작성) | 공지 상세(수정) }
  const [opening, setOpening] = useState(null) // 상세를 불러오는 중인 noticeId
  const [target, setTarget] = useState(null) // 삭제 확인 중인 공지
  const [busy, setBusy] = useState(false)

  const fetcher = useCallback((signal) => listNotices({ page, size: PAGE_SIZE }, { signal }), [page])
  const { data, error, loading, reload } = useAdminList(fetcher)
  const items = data?.items ?? []

  const openEdit = async (item) => {
    setOpening(item.noticeId)
    try {
      setForm({ notice: await fetchNotice(item.noticeId) })
    } catch (e) {
      showToast(e.code === 'NOT_FOUND' ? '이미 삭제된 공지입니다.' : e.message, 'error')
      reload()
    } finally {
      setOpening(null)
    }
  }

  const saved = () => {
    showToast(form.notice ? '공지를 수정했습니다.' : '공지를 올렸습니다.')
    if (!form.notice) setPage(0) // 새 공지는 맨 앞 페이지 맨 위에 나온다
    setForm(null)
    reload()
  }

  const remove = async () => {
    setBusy(true)
    try {
      await deleteNotice(target.noticeId)
      showToast('공지를 삭제했습니다.')
    } catch (e) {
      showToast(e.code === 'NOT_FOUND' ? '이미 삭제된 공지입니다.' : e.message, 'error')
    } finally {
      setBusy(false)
      setTarget(null)
      reload()
    }
  }

  return (
    <section className="admin-section" aria-label="공지">
      <div className="admin-toolbar">
        <span className="bt-muted admin-total">
          {data ? `공지 ${data.totalElements.toLocaleString()}개` : ''}
        </span>
        <button type="button" className="bt-btn bt-btn-primary bt-btn-sm" onClick={() => setForm({ notice: null })}>
          <Plus className="bt-icon" aria-hidden="true" />
          공지 작성
        </button>
      </div>
      {items.length > 0 && (
        <div className="admin-table-wrap">
          <table className="admin-table">
            <thead>
              <tr>
                <th scope="col">제목</th>
                <th scope="col">노출 위치</th>
                <th scope="col">작성일</th>
                <th scope="col">관리</th>
              </tr>
            </thead>
            <tbody>
              {items.map((notice) => (
                <tr key={notice.noticeId}>
                  <td className="admin-target">
                    <span className="admin-target-text">{notice.title}</span>
                  </td>
                  <td>
                    <span className="bt-badge">{DISPLAY_LABEL[notice.display]}</span>
                  </td>
                  <td className="admin-date">{formatDateTime(notice.createdAt)}</td>
                  <td>
                    <div className="admin-actions">
                      <button
                        type="button"
                        className="bt-btn bt-btn-sm"
                        disabled={opening != null}
                        onClick={() => openEdit(notice)}
                      >
                        {opening === notice.noticeId ? '불러오는 중' : '수정'}
                      </button>
                      <button
                        type="button"
                        className="bt-btn bt-btn-sm bt-btn-danger"
                        onClick={() => setTarget(notice)}
                      >
                        삭제
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      <AdminListStatus
        loading={loading}
        error={error}
        empty={data && items.length === 0}
        emptyText="등록된 공지가 없습니다. 공지 작성으로 첫 공지를 올려 보세요."
      />
      {data && <AdminPagination page={data.page} totalPages={data.totalPages} onChange={setPage} />}

      {form && <AdminNoticeForm notice={form.notice} onSaved={saved} onClose={() => setForm(null)} />}
      {target && (
        <ConfirmDialog
          title="공지를 삭제할까요?"
          description={`"${target.title}"을(를) 삭제합니다. 홈과 커뮤니티에서 바로 사라지고 되돌릴 수 없습니다.`}
          confirmLabel="삭제"
          busy={busy}
          onConfirm={remove}
          onCancel={() => setTarget(null)}
        />
      )}
    </section>
  )
}
