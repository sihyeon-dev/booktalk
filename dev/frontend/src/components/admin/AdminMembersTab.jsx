import { useCallback, useState } from 'react'
import { listAdminMembers } from '../../api/admin'
import { AdminListStatus, AdminPagination, AdminSearch } from './adminParts'
import { formatDateTime } from './adminFormat'
import { useAdminList } from './useAdminList'

/** 회원 탭 (prd.md 4.8): 닉네임·이메일 검색, 조회만(정지·삭제 없음) */
export function AdminMembersTab() {
  const [keyword, setKeyword] = useState('')
  const [page, setPage] = useState(0)
  const fetcher = useCallback((signal) => listAdminMembers({ keyword, page }, { signal }), [keyword, page])
  const { data, error, loading } = useAdminList(fetcher)
  const items = data?.items ?? []

  return (
    <section className="admin-section" aria-label="회원">
      <div className="admin-toolbar">
        <AdminSearch
          placeholder="닉네임 또는 이메일"
          onSearch={(value) => {
            setKeyword(value)
            setPage(0)
          }}
        />
        {data && <span className="bt-muted admin-total">회원 {data.totalElements}명</span>}
      </div>
      {items.length > 0 && (
        <div className="admin-table-wrap">
          <table className="admin-table">
            <thead>
              <tr>
                <th scope="col" className="admin-num">
                  번호
                </th>
                <th scope="col">닉네임</th>
                <th scope="col">이메일</th>
                <th scope="col">권한</th>
                <th scope="col">가입일</th>
              </tr>
            </thead>
            <tbody>
              {items.map((member) => (
                <tr key={member.memberId}>
                  <td className="admin-num">{member.memberId}</td>
                  <td>{member.nickname}</td>
                  <td>{member.email}</td>
                  <td>
                    {member.role === 'ADMIN' ? <span className="bt-badge bt-badge-cloth">관리자</span> : '회원'}
                  </td>
                  <td className="admin-date">{formatDateTime(member.createdAt)}</td>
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
        emptyText={keyword ? '검색 결과가 없습니다.' : '회원이 없습니다.'}
      />
      {data && <AdminPagination page={data.page} totalPages={data.totalPages} onChange={setPage} />}
    </section>
  )
}
