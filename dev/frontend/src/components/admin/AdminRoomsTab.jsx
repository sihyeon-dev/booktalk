import { useCallback, useState } from 'react'
import { Link } from 'react-router'
import { closeAdminRoom, listAdminRooms } from '../../api/admin'
import { ConfirmDialog } from '../ConfirmDialog'
import { useToast } from '../toastContext'
import { AdminFilter, AdminListStatus, AdminPagination, AdminSearch } from './adminParts'
import { formatDateTime } from './adminFormat'
import { useAdminList } from './useAdminList'

const STATUS_OPTIONS = [
  { value: null, label: '전체' },
  { value: 'OPEN', label: '진행 중' },
  { value: 'ENDED', label: '종료' },
  { value: 'CLOSED', label: '폐쇄' },
]

const STATUS_LABEL = { OPEN: '진행 중', ENDED: '종료', CLOSED: '폐쇄' }

/** 대화방 탭 (prd.md 4.8): 방장·참여자·상태 확인, 폐쇄 */
export function AdminRoomsTab() {
  const { showToast } = useToast()
  const [status, setStatus] = useState(null)
  const [keyword, setKeyword] = useState('')
  const [page, setPage] = useState(0)
  const [target, setTarget] = useState(null)
  const [busy, setBusy] = useState(false)

  const fetcher = useCallback(
    (signal) => listAdminRooms({ status, keyword, page }, { signal }),
    [status, keyword, page],
  )
  const { data, error, loading, reload } = useAdminList(fetcher)
  const items = data?.items ?? []

  const close = async () => {
    setBusy(true)
    try {
      await closeAdminRoom(target.roomId)
      showToast('대화방을 폐쇄했습니다.')
    } catch (e) {
      showToast(e.message, 'error')
    } finally {
      setBusy(false)
      setTarget(null)
      reload()
    }
  }

  return (
    <section className="admin-section" aria-label="대화방">
      <div className="admin-toolbar">
        <AdminFilter
          label="방 상태"
          options={STATUS_OPTIONS}
          value={status}
          onChange={(value) => {
            setStatus(value)
            setPage(0)
          }}
        />
        <AdminSearch
          placeholder="방 제목 또는 책 제목"
          onSearch={(value) => {
            setKeyword(value)
            setPage(0)
          }}
        />
      </div>
      {items.length > 0 && (
        <div className="admin-table-wrap">
          <table className="admin-table">
            <thead>
              <tr>
                <th scope="col">대화방</th>
                <th scope="col">방장</th>
                <th scope="col" className="admin-num">
                  참여자
                </th>
                <th scope="col">상태</th>
                <th scope="col">개설일</th>
                <th scope="col">관리</th>
              </tr>
            </thead>
            <tbody>
              {items.map((room) => (
                <tr key={room.roomId} className={room.status === 'CLOSED' ? 'admin-row-deleted' : undefined}>
                  <td className="admin-target">
                    <Link to={`/rooms/${room.roomId}`} className="admin-target-text">
                      {room.title}
                    </Link>
                    <span className="bt-muted admin-sub">{room.bookTitle}</span>
                  </td>
                  <td>{room.ownerNickname ?? <span className="bt-muted">없음</span>}</td>
                  <td className="admin-num">
                    {room.participantCount}/{room.maxMembers}
                  </td>
                  <td>
                    <span className={room.status === 'OPEN' ? 'bt-badge bt-badge-live' : 'bt-badge'}>
                      {STATUS_LABEL[room.status]}
                    </span>
                  </td>
                  <td className="admin-date">{formatDateTime(room.createdAt)}</td>
                  <td>
                    {room.status !== 'CLOSED' && (
                      <button
                        type="button"
                        className="bt-btn bt-btn-sm bt-btn-danger"
                        onClick={() => setTarget(room)}
                      >
                        폐쇄
                      </button>
                    )}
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
        emptyText={keyword || status ? '조건에 맞는 대화방이 없습니다.' : '대화방이 없습니다.'}
      />
      {data && <AdminPagination page={data.page} totalPages={data.totalPages} onChange={setPage} />}

      {target && (
        <ConfirmDialog
          title="대화방을 폐쇄할까요?"
          description={`"${target.title}"을(를) 폐쇄합니다. 더는 대화할 수 없고, 참여자는 지난 메시지만 읽을 수 있습니다. 이 방의 대기 중 신고도 모두 처리 완료로 바꿉니다.`}
          confirmLabel="폐쇄"
          busy={busy}
          onConfirm={close}
          onCancel={() => setTarget(null)}
        />
      )}
    </section>
  )
}
