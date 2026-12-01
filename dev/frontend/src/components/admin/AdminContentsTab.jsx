import { useCallback, useState } from 'react'
import { Link } from 'react-router'
import { deleteAdminComment, deleteAdminPost, listAdminComments, listAdminPosts } from '../../api/admin'
import { ConfirmDialog } from '../ConfirmDialog'
import { useToast } from '../toastContext'
import { AdminFilter, AdminListStatus, AdminPagination, AdminSearch } from './adminParts'
import { formatDateTime } from './adminFormat'
import { useAdminList } from './useAdminList'

const KIND_OPTIONS = [
  { value: 'POST', label: '게시글' },
  { value: 'COMMENT', label: '댓글' },
]

/** 게시글·댓글 탭 (prd.md 4.8): 검색, 삭제(삭제된 것도 표에 남아 "삭제됨"으로 보임) */
export function AdminContentsTab() {
  const { showToast } = useToast()
  const [kind, setKind] = useState('POST')
  const [keyword, setKeyword] = useState('')
  const [page, setPage] = useState(0)
  const [target, setTarget] = useState(null) // 지울 글·댓글 한 줄
  const [busy, setBusy] = useState(false)

  const fetcher = useCallback(
    (signal) =>
      kind === 'POST'
        ? listAdminPosts({ keyword, page }, { signal })
        : listAdminComments({ keyword, page }, { signal }),
    [kind, keyword, page],
  )
  const { data, error, loading, reload } = useAdminList(fetcher)
  // 게시글↔댓글을 바꾼 직후에는 이전 종류의 줄이 남아 있으므로 불러오는 동안은 비운다.
  const items = loading ? [] : (data?.items ?? [])
  const isPost = kind === 'POST'

  const remove = async () => {
    setBusy(true)
    try {
      if (isPost) await deleteAdminPost(target.postId)
      else await deleteAdminComment(target.commentId)
      showToast(isPost ? '게시글을 삭제했습니다.' : '댓글을 삭제했습니다.')
    } catch (e) {
      showToast(e.message, 'error')
    } finally {
      setBusy(false)
      setTarget(null)
      reload()
    }
  }

  return (
    <section className="admin-section" aria-label="게시글·댓글">
      <div className="admin-toolbar">
        <AdminFilter
          label="종류"
          options={KIND_OPTIONS}
          value={kind}
          onChange={(value) => {
            setKind(value)
            setPage(0)
          }}
        />
        <AdminSearch
          key={kind}
          placeholder={isPost ? '제목 또는 작성자' : '댓글 내용 또는 작성자'}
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
                <th scope="col">{isPost ? '제목' : '댓글'}</th>
                <th scope="col">작성자</th>
                {isPost && (
                  <th scope="col" className="admin-num">
                    댓글
                  </th>
                )}
                <th scope="col">작성일</th>
                <th scope="col">관리</th>
              </tr>
            </thead>
            <tbody>
              {items.map((item) => {
                const deleted = Boolean(item.deletedAt)
                return (
                  <tr key={isPost ? item.postId : item.commentId} className={deleted ? 'admin-row-deleted' : undefined}>
                    <td className="admin-target">
                      {isPost ? (
                        <Link to={`/community/${item.postId}`} className="admin-target-text">
                          {item.title}
                        </Link>
                      ) : (
                        <>
                          <span className="admin-target-text">{item.content}</span>
                          <Link to={`/community/${item.postId}`} className="bt-muted admin-sub">
                            글: {item.postTitle}
                          </Link>
                        </>
                      )}
                    </td>
                    <td>{item.writerNickname}</td>
                    {isPost && <td className="admin-num">{item.commentCount}</td>}
                    <td className="admin-date">{formatDateTime(item.createdAt)}</td>
                    <td>
                      {deleted ? (
                        <span className="bt-badge">삭제됨</span>
                      ) : (
                        <button
                          type="button"
                          className="bt-btn bt-btn-sm bt-btn-danger"
                          onClick={() => setTarget(item)}
                        >
                          삭제
                        </button>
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
        emptyText={keyword ? '검색 결과가 없습니다.' : isPost ? '게시글이 없습니다.' : '댓글이 없습니다.'}
      />
      {data && <AdminPagination page={data.page} totalPages={data.totalPages} onChange={setPage} />}

      {target && (
        <ConfirmDialog
          title={isPost ? '게시글을 삭제할까요?' : '댓글을 삭제할까요?'}
          description={`"${isPost ? target.title : target.content}"을(를) 삭제하고, 이 대상의 대기 중 신고를 모두 처리 완료로 바꿉니다.`}
          confirmLabel="삭제"
          busy={busy}
          onConfirm={remove}
          onCancel={() => setTarget(null)}
        />
      )}
    </section>
  )
}
