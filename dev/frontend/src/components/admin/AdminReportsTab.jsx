import { useCallback, useState } from 'react'
import { Link } from 'react-router'
import { listAdminReports, rejectReport, resolveReport } from '../../api/admin'
import { ConfirmDialog } from '../ConfirmDialog'
import { useToast } from '../toastContext'
import { AdminFilter, AdminListStatus, AdminPagination } from './adminParts'
import { formatDateTime } from './adminFormat'
import { useAdminList } from './useAdminList'

const STATUS_OPTIONS = [
  { value: 'PENDING', label: '처리 대기' },
  { value: 'RESOLVED', label: '처리 완료' },
  { value: 'REJECTED', label: '반려' },
]

const TYPE_OPTIONS = [
  { value: null, label: '전체' },
  { value: 'ROOM', label: '대화방' },
  { value: 'POST', label: '게시글' },
  { value: 'COMMENT', label: '댓글' },
]

const TYPE_LABEL = { ROOM: '대화방', POST: '게시글', COMMENT: '댓글' }

const REASON_LABEL = {
  SPAM: '스팸·광고',
  ABUSE: '욕설·비하·혐오',
  OBSCENE: '음란·부적절한 내용',
  OFF_TOPIC: '책과 관계없는 내용',
  ETC: '기타',
}

const STATE_LABEL = { OPEN: '진행 중', ENDED: '종료', CLOSED: '폐쇄', ACTIVE: '게시 중', DELETED: '삭제됨' }

/** 처리 버튼 문구: 대화방은 폐쇄, 글·댓글은 삭제 */
function resolveLabel(targetType) {
  return targetType === 'ROOM' ? '폐쇄' : '삭제'
}

function targetLink(report) {
  const { targetType, targetId, target } = report
  if (targetType === 'ROOM') return `/rooms/${targetId}`
  return target?.postId ? `/community/${target.postId}` : null
}

/** 신고 처리 탭 (W-18 기본 탭, prd.md 4.8): 처리 대기/완료/반려, 대상 종류 필터, 삭제·폐쇄·반려 */
export function AdminReportsTab() {
  const { showToast } = useToast()
  const [status, setStatus] = useState('PENDING')
  const [targetType, setTargetType] = useState(null)
  const [page, setPage] = useState(0)
  const [confirm, setConfirm] = useState(null) // { report, action: 'resolve' | 'reject' }
  const [busy, setBusy] = useState(false)

  const fetcher = useCallback(
    (signal) => listAdminReports({ status, targetType, page }, { signal }),
    [status, targetType, page],
  )
  const { data, error, loading, reload } = useAdminList(fetcher)

  const run = async () => {
    const { report, action } = confirm
    setBusy(true)
    try {
      if (action === 'resolve') {
        await resolveReport(report.reportId)
        showToast(`${TYPE_LABEL[report.targetType]}을 ${resolveLabel(report.targetType)}하고 신고를 처리했습니다.`)
      } else {
        await rejectReport(report.reportId)
        showToast('신고를 반려했습니다.')
      }
      reload()
    } catch (e) {
      showToast(e.message, 'error')
      reload()
    } finally {
      setBusy(false)
      setConfirm(null)
    }
  }

  const items = data?.items ?? []
  return (
    <section className="admin-section" aria-label="신고 처리">
      <div className="admin-toolbar">
        <AdminFilter
          label="처리 상태"
          options={STATUS_OPTIONS}
          value={status}
          onChange={(value) => {
            setStatus(value)
            setPage(0)
          }}
        />
        <AdminFilter
          label="대상 종류"
          options={TYPE_OPTIONS}
          value={targetType}
          onChange={(value) => {
            setTargetType(value)
            setPage(0)
          }}
        />
      </div>

      {items.length > 0 && (
        <div className="admin-table-wrap">
          <table className="admin-table">
            <thead>
              <tr>
                <th scope="col">대상</th>
                <th scope="col">사유</th>
                <th scope="col" className="admin-num">
                  누적
                </th>
                <th scope="col">신고자</th>
                <th scope="col">신고일</th>
                <th scope="col">{status === 'PENDING' ? '처리' : '처리자'}</th>
              </tr>
            </thead>
            <tbody>
              {items.map((report) => {
                const link = targetLink(report)
                return (
                  <tr key={report.reportId}>
                    <td className="admin-target">
                      <span className="bt-badge">{TYPE_LABEL[report.targetType]}</span>
                      {report.target ? (
                        <>
                          {link ? (
                            <Link to={link} className="admin-target-text">
                              {report.target.text}
                            </Link>
                          ) : (
                            <span className="admin-target-text">{report.target.text}</span>
                          )}
                          <span className="bt-muted admin-sub">
                            {report.target.writerNickname ?? '방장 없음'} ·{' '}
                            {STATE_LABEL[report.target.state] ?? report.target.state}
                          </span>
                        </>
                      ) : (
                        <span className="bt-muted">대상을 찾을 수 없음</span>
                      )}
                    </td>
                    <td>
                      {REASON_LABEL[report.reason]}
                      {report.detail && <span className="bt-muted admin-sub">{report.detail}</span>}
                    </td>
                    <td className="admin-num">{report.sameTargetCount}</td>
                    <td>{report.reporterNickname}</td>
                    <td className="admin-date">{formatDateTime(report.createdAt)}</td>
                    <td>
                      {report.status === 'PENDING' ? (
                        <div className="admin-actions">
                          <button
                            type="button"
                            className="bt-btn bt-btn-sm bt-btn-danger"
                            onClick={() => setConfirm({ report, action: 'resolve' })}
                          >
                            {resolveLabel(report.targetType)}
                          </button>
                          <button
                            type="button"
                            className="bt-btn bt-btn-sm"
                            onClick={() => setConfirm({ report, action: 'reject' })}
                          >
                            반려
                          </button>
                        </div>
                      ) : (
                        <span className="admin-sub">
                          {report.processedByNickname}
                          <span className="bt-muted"> · {formatDateTime(report.processedAt)}</span>
                        </span>
                      )}
                    </td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      )}
      <AdminListStatus
        loading={loading}
        error={error}
        empty={data && items.length === 0}
        emptyText={status === 'PENDING' ? '처리할 신고가 없습니다.' : '신고 내역이 없습니다.'}
      />
      {data && <AdminPagination page={data.page} totalPages={data.totalPages} onChange={setPage} />}

      {confirm && (
        <ConfirmDialog
          title={
            confirm.action === 'resolve'
              ? `${TYPE_LABEL[confirm.report.targetType]}을 ${resolveLabel(confirm.report.targetType)}할까요?`
              : '신고를 반려할까요?'
          }
          description={
            confirm.action === 'resolve'
              ? `"${confirm.report.target?.text ?? ''}"을(를) ${resolveLabel(confirm.report.targetType)}하고, 이 대상에 들어온 대기 중 신고를 모두 처리 완료로 바꿉니다.`
              : '이 신고 한 건만 반려합니다. 대상은 그대로 남습니다.'
          }
          confirmLabel={confirm.action === 'resolve' ? resolveLabel(confirm.report.targetType) : '반려'}
          busy={busy}
          onConfirm={run}
          onCancel={() => setConfirm(null)}
        />
      )}
    </section>
  )
}
