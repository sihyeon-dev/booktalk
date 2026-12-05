import { Megaphone } from 'lucide-react'
import { useEffect, useState } from 'react'
import { listNotices } from '../../api/notices'
import { Pagination } from '../Pagination'
import { NoticeModal } from '../notice/NoticeWidget'
import { formatNoticeDate } from '../notice/noticeFormat'
import { listSearch } from './listParams'
import { Loading, Notice } from './ListStates'
import { formatListDate } from './postFormat'

const PINNED_SIZE = 3 // 전체글 맨 위에 고정해 보여 줄 공지 수 (제안)

/**
 * 커뮤니티 "공지" 탭 (prd.md 4.7, api-spec.md 7장·8장). 게시글이 아니라 공지 API(display=COMMUNITY)를 쓴다.
 * 표 모양은 글 목록과 같고, 제목을 누르면 홈 공지사항과 같은 팝업으로 본문을 연다(공지 화면을 따로 두지 않음).
 * 페이지 번호는 글 목록과 같은 주소 조건(?view=NOTICE&page=)을 쓴다.
 */
export function NoticeList({ params }) {
  const { size, page } = params
  const requestKey = `${size}#${page}`
  const [result, setResult] = useState({ key: null, data: null, error: null })
  const [reloadSeq, setReloadSeq] = useState(0)
  const [openId, setOpenId] = useState(null)
  const loaded = result.key === `${requestKey}#${reloadSeq}`

  useEffect(() => {
    const controller = new AbortController()
    const key = `${requestKey}#${reloadSeq}`
    listNotices({ display: 'COMMUNITY', size, page: page - 1 }, { signal: controller.signal })
      .then((data) => setResult({ key, data, error: null }))
      .catch((error) => {
        if (!controller.signal.aborted) setResult({ key, data: null, error })
      })
    return () => controller.abort()
  }, [size, page, requestKey, reloadSeq])

  if (!loaded) return <Loading />
  if (result.error) {
    return (
      <Notice alert title="공지를 불러오지 못했습니다" description={result.error.message}>
        <button type="button" className="bt-btn" onClick={() => setReloadSeq((n) => n + 1)}>
          다시 시도
        </button>
      </Notice>
    )
  }

  const data = result.data
  if (data.items.length === 0) {
    return <Notice title="등록된 공지가 없습니다" description="관리자가 커뮤니티 공지를 올리면 여기에 보입니다." />
  }

  return (
    <div className="post-list">
      <div className="post-table-wrap">
        <table className="post-table">
          <thead>
            <tr>
              <th scope="col" className="post-col-category">
                구분
              </th>
              <th scope="col">제목</th>
              <th scope="col" className="post-col-writer">
                작성자
              </th>
              <th scope="col" className="post-col-date">
                날짜
              </th>
            </tr>
          </thead>
          <tbody>
            {data.items.map((notice) => (
              <NoticeRow key={notice.noticeId} notice={notice} onOpen={setOpenId} />
            ))}
          </tbody>
        </table>
      </div>
      <div className="post-pages">
        <Pagination
          page={page}
          totalPages={data.totalPages}
          makeLink={(n) => `/community${listSearch({ ...params, page: n })}`}
        />
      </div>
      {openId != null && <NoticeModal noticeId={openId} onClose={() => setOpenId(null)} />}
    </div>
  )
}

/**
 * 전체글 목록 맨 위에 고정하는 공지 (prd.md 4.7 "공지는 맨 위 고정"). 커뮤니티 공지 최신 몇 개.
 * 공지가 없거나 불러오지 못하면 아무것도 그리지 않는다(글 목록이 주인공이므로).
 */
export function PinnedNotices() {
  const [notices, setNotices] = useState([])
  const [openId, setOpenId] = useState(null)

  useEffect(() => {
    const controller = new AbortController()
    listNotices({ display: 'COMMUNITY', size: PINNED_SIZE }, { signal: controller.signal })
      .then((data) => setNotices(data.items))
      .catch(() => {
        if (!controller.signal.aborted) setNotices([])
      })
    return () => controller.abort()
  }, [])

  if (notices.length === 0) return null
  return (
    <section className="post-pinned" aria-label="고정 공지">
      <ul>
        {notices.map((notice) => (
          <li key={notice.noticeId}>
            <button type="button" className="post-pinned-item" onClick={() => setOpenId(notice.noticeId)}>
              <span className="bt-badge bt-badge-cloth">
                <Megaphone className="bt-icon" aria-hidden="true" />
                공지
              </span>
              <span className="post-pinned-title">{notice.title}</span>
              <span className="post-pinned-date">{formatNoticeDate(notice.createdAt)}</span>
            </button>
          </li>
        ))}
      </ul>
      {openId != null && <NoticeModal noticeId={openId} onClose={() => setOpenId(null)} />}
    </section>
  )
}

function NoticeRow({ notice, onOpen }) {
  return (
    <tr>
      <td>
        <span className="bt-badge bt-badge-cloth">공지</span>
      </td>
      <td className="post-cell-title">
        <button type="button" className="post-notice-open" onClick={() => onOpen(notice.noticeId)}>
          <span className="post-title-text">{notice.title}</span>
        </button>
        <div className="post-mobile-meta">
          <span>공지</span>
          <span>관리자</span>
          <span>{formatListDate(notice.createdAt)}</span>
        </div>
      </td>
      <td className="post-cell-writer">관리자</td>
      {/* 표 날짜는 글 목록과 같은 짧은 형식(오늘이면 시각, 올해면 월.일) */}
      <td className="post-cell-num">{formatListDate(notice.createdAt)}</td>
    </tr>
  )
}
