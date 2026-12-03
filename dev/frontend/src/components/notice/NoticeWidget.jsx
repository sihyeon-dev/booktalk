import { useEffect, useState } from 'react'
import { fetchNotice, listNotices } from '../../api/notices'
import { Modal } from '../Modal'
import { formatNoticeDate } from './noticeFormat'
import '../../styles/report.css'

const WIDGET_SIZE = 3 // 홈 오른쪽 공지사항 개수 (제안)


/**
 * 홈 오른쪽 "공지사항" 위젯 (prd.md 4.3·4.8, api-spec.md 8장). 비회원도 본다.
 * 홈 노출 공지(HOME·BOTH) 최신 몇 개의 제목을 보여 주고, 누르면 팝업으로 본문을 연다(공지 화면을 따로 두지 않음).
 */
export function NoticeWidget() {
  const [result, setResult] = useState({ notices: null, error: false })
  const [openId, setOpenId] = useState(null)

  useEffect(() => {
    const controller = new AbortController()
    listNotices({ display: 'HOME', size: WIDGET_SIZE }, { signal: controller.signal })
      .then((data) => setResult({ notices: data.items, error: false }))
      .catch(() => {
        if (!controller.signal.aborted) setResult({ notices: [], error: true })
      })
    return () => controller.abort()
  }, [])

  return (
    <section className="bt-panel" aria-label="공지사항">
      <h2 className="bt-panel-title">공지사항</h2>
      {result.notices == null ? (
        <p className="bt-help">불러오는 중</p>
      ) : result.error ? (
        <p className="bt-help bt-help-error">불러오지 못했습니다.</p>
      ) : result.notices.length === 0 ? (
        <p className="bt-help">등록된 공지가 없습니다.</p>
      ) : (
        <ul className="notice-list">
          {result.notices.map((notice) => (
            <li key={notice.noticeId}>
              <button type="button" className="notice-item" onClick={() => setOpenId(notice.noticeId)}>
                <span className="notice-item-title">{notice.title}</span>
                <span className="notice-item-date">{formatNoticeDate(notice.createdAt)}</span>
              </button>
            </li>
          ))}
        </ul>
      )}
      {openId != null && <NoticeModal noticeId={openId} onClose={() => setOpenId(null)} />}
    </section>
  )
}

/** 공지 본문 팝업. 열 때마다 상세를 다시 불러온다(목록에는 본문이 없음). 커뮤니티 공지 탭·고정 공지도 같이 쓴다. */
export function NoticeModal({ noticeId, onClose }) {
  const [state, setState] = useState({ notice: null, error: null })

  useEffect(() => {
    const controller = new AbortController()
    fetchNotice(noticeId, { signal: controller.signal })
      .then((notice) => setState({ notice, error: null }))
      .catch((e) => {
        if (!controller.signal.aborted) setState({ notice: null, error: e })
      })
    return () => controller.abort()
  }, [noticeId])

  const { notice, error } = state
  const title = notice?.title ?? '공지사항'
  return (
    <Modal
      title={title}
      onClose={onClose}
      footer={
        <button type="button" className="bt-btn" onClick={onClose}>
          닫기
        </button>
      }
    >
      {error ? (
        <p className="bt-help bt-help-error" role="alert">
          {error.code === 'NOT_FOUND' ? '삭제되었거나 없는 공지입니다.' : error.message}
        </p>
      ) : !notice ? (
        <p className="bt-help">불러오는 중</p>
      ) : (
        <>
          <p className="notice-date">관리자 · {formatNoticeDate(notice.createdAt)}</p>
          {/* 글자 그대로 보여 준다(줄바꿈 유지). HTML로 해석하지 않는다(api-spec.md 1.2) */}
          <p className="notice-content">{notice.content}</p>
        </>
      )}
    </Modal>
  )
}
