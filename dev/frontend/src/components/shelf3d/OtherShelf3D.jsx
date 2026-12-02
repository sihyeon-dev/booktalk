import { ArrowLeft, BarChart3, BookOpen, ChevronLeft, ChevronRight, Lock, LogIn, MessageSquare, X } from 'lucide-react'
import { useCallback, useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router'
import { listNotes } from '../../api/notes'
import { useAuth } from '../../auth/authContext'
import { LoginPanel } from '../LoginPanel'
import { stageLabel } from '../shelf/decorView'
import { Guestbook } from '../shelf/Guestbook'
import { ReadingStats } from '../shelf/ReadingStats'
import { ShelfBookView } from '../shelf/ShelfBookView'
import { ShelfStats } from '../shelf/ShelfHeaderParts'
import { ShelfLikeButton } from '../shelf/ShelfLikeButton'
import { readStatusLabel } from '../shelf/shelfFormat'
import { StageProgress } from '../shelf/StageProgress'
import { Bookcase3D } from './Bookcase3D'
import { settlePlacements } from './placement'
import { furnitureSpec } from './roomSpec'
import { notesPageTexture } from './textures'
import '../../styles/shelf3d.css'

const noop = () => {}

/** 펼친 쪽에 노트가 몇 쪽인지(쪽 넘김 버튼용) */
function countNotePages(notes) {
  if (!Array.isArray(notes) || notes.length === 0) return 1
  const r = notesPageTexture(notes, 0)
  r.texture.dispose()
  return r.pageCount
}

/**
 * 다른 사람의 서재 3D 화면(W-14, 읽기 전용, shelf-3d.md 9장 4번 2026-12-03 사용자 결정).
 * 내 서재와 같은 방·가구·책·놓인 물건을 보여 주고 편집(책 등록·상태·놓기·보관함)은 없다.
 * 책을 누르면 크게 보고 펼친다. 왼쪽 쪽은 읽기 기록·한줄평, 오른쪽 쪽의 독서 노트는 주인만 본다(노트 API는 내 노트만).
 * 좋아요·방명록·독서 통계·서재 정보는 오른쪽 위 버튼의 패널. 앱 헤더는 내 서재처럼 숨기고 왼쪽 위 홈 버튼과 탭을 둔다.
 * 비회원은 오른쪽 로그인 영역이 숨겨지므로 "로그인" 버튼(또는 좋아요·방명록이 로그인을 요청할 때) 패널에 로그인 칸을 연다.
 *
 * @param shelf 서재 정보(GET /api/shelves/{id}): nickname, isPublic, mine, liked, stats, decor
 * @param books 책장의 책(GET /api/shelves/{id}/books)
 */
export default function OtherShelf3D({ shelf, books, onLikeChange, switchEl, onContextLost }) {
  const { isMember, loginPrompt } = useAuth()
  const decor = shelf.decor
  const [zoomed, setZoomed] = useState(false)
  const [focus, setFocus] = useState(null) // { id, open, closing, intro }
  const [panel, setPanel] = useState(null) // 'info' | 'stats' | 'guestbook' | 'book' | 'login'
  const [notePage, setNotePage] = useState(0)
  const [notesState, setNotesState] = useState({ key: null, list: null })

  // 좋아요·방명록이 로그인을 요청하면 로그인 칸을 연다(헤더·오른쪽 영역이 숨겨져 있으므로)
  const [lastPrompt, setLastPrompt] = useState(loginPrompt)
  if (loginPrompt !== lastPrompt) {
    setLastPrompt(loginPrompt)
    if (loginPrompt && !isMember) setPanel('login')
  }

  const position = focus ? books.findIndex((b) => b.shelfBookId === focus.id) : -1
  const focusItem = position >= 0 ? books[position] : null
  const workId = focusItem?.book.workId
  // 독서 노트는 주인만 본다. 주인이 자기 서재 주소로 들어온 경우만 자기 노트를 불러온다
  const notesKey = shelf.mine && workId ? workId : null
  const notes = !shelf.mine ? 'private' : notesState.key === notesKey ? notesState.list : null
  const notePages = useMemo(() => countNotePages(notes), [notes])

  useEffect(() => {
    if (!notesKey) return
    const controller = new AbortController()
    listNotes({ workId: notesKey, size: 50 }, { signal: controller.signal })
      .then((data) => setNotesState({ key: notesKey, list: data.items }))
      .catch((e) => {
        if (!controller.signal.aborted) setNotesState({ key: notesKey, list: e.status === 401 ? [] : 'error' })
      })
    return () => controller.abort()
  }, [notesKey])

  const spec = useMemo(() => furnitureSpec(decor.stage, books.length), [decor.stage, books.length])
  const placed = useMemo(() => settlePlacements(decor.placedItems, spec), [decor.placedItems, spec])

  const openBook = useCallback((id) => {
    setPanel((p) => (p === 'book' ? p : null))
    setNotePage(0)
    setFocus({ id, open: false, closing: false, intro: false })
  }, [])

  const closeBook = useCallback(() => {
    setPanel((p) => (p === 'book' ? null : p))
    setFocus((f) => (f ? { ...f, open: false, closing: true } : f))
  }, [])

  // Esc는 한 단계씩 뒤로: 크게 보기 → 패널 → 확대 → 방 전체
  useEffect(() => {
    function onKey(e) {
      if (e.key !== 'Escape' || document.querySelector('.app-modal')) return
      if (focus) closeBook()
      else if (panel) setPanel(null)
      else if (zoomed) setZoomed(false)
    }
    document.addEventListener('keydown', onKey)
    return () => document.removeEventListener('keydown', onKey)
  }, [focus, panel, zoomed, closeBook])

  const focusing = Boolean(focus)
  const togglePanel = (name) => setPanel((p) => (p === name ? null : name))
  const classes = ['s3d', zoomed && 's3d-zoomed', focusing && 's3d-focusing'].filter(Boolean).join(' ')

  return (
    <div className={classes}>
      <div className="s3d-canvas">
        <Bookcase3D
          books={books}
          selectedId={focus?.id ?? null}
          onSelect={openBook}
          stage={decor.stage}
          zoomed={zoomed}
          onZoom={(z) => {
            setZoomed(z)
            if (z) setPanel(null)
          }}
          focus={focus}
          notes={notes}
          notePage={Math.min(notePage, notePages - 1)}
          onFocusToggle={() => setFocus((f) => (f ? { ...f, open: !f.open } : f))}
          onFocusOutside={closeBook}
          onFocusClosed={() => setFocus(null)}
          onIntroDone={noop}
          landingId={null}
          placedItems={placed}
          shelfName={`${shelf.nickname}의 서재`}
          growSeq={0}
          onContextLost={onContextLost}
        />
      </div>

      <div className="s3d-top-left">
        <Link className="s3d-home" to="/" aria-label="북톡 홈으로">
          <span className="bt-logo-mark" aria-hidden="true">
            <i />
            <i />
            <i />
          </span>
          홈
        </Link>
        {switchEl}
      </div>

      <nav className="s3d-actions" aria-label="서재 메뉴">
        <button
          type="button"
          className="s3d-btn"
          aria-pressed={panel === 'info'}
          aria-label={`${shelf.nickname}의 서재, ${stageLabel(decor.stage)}${shelf.isPublic ? '' : ', 비공개'}`}
          onClick={() => togglePanel('info')}
        >
          {!shelf.isPublic && <Lock className="bt-icon" aria-hidden="true" />}
          {shelf.nickname}의 서재 <span className="s3d-lv">{stageLabel(decor.stage)}</span>
        </button>
        {shelf.mine ? (
          <Link className="s3d-btn s3d-btn-primary" to="/shelf">
            내 서재에서 편집하기
          </Link>
        ) : (
          <ShelfLikeButton shelfId={shelf.shelfId} liked={shelf.liked} likeCount={shelf.stats.likeCount} onChange={onLikeChange} />
        )}
        <button type="button" className="s3d-btn" aria-pressed={panel === 'stats'} onClick={() => togglePanel('stats')}>
          <BarChart3 className="bt-icon" aria-hidden="true" />
          독서 통계
        </button>
        <button type="button" className="s3d-btn" aria-pressed={panel === 'guestbook'} onClick={() => togglePanel('guestbook')}>
          <MessageSquare className="bt-icon" aria-hidden="true" />
          방명록
        </button>
        {!isMember && (
          <button type="button" className="s3d-btn" aria-pressed={panel === 'login'} onClick={() => togglePanel('login')}>
            <LogIn className="bt-icon" aria-hidden="true" />
            로그인
          </button>
        )}
      </nav>

      {panel === 'info' && (
        <aside className="s3d-panel" aria-label="서재 정보">
          <div className="s3d-panel-head">
            <h2>
              {shelf.nickname}의 서재{!shelf.isPublic && ' (비공개)'}
            </h2>
            <span className="s3d-count">{books.length}권</span>
          </div>
          <StageProgress decor={decor} mine={shelf.mine} />
          <ShelfStats stats={shelf.stats} />
        </aside>
      )}
      {panel === 'stats' && (
        <aside className="s3d-panel s3d-panel-wide" aria-label="독서 통계">
          <ReadingStats shelfId={shelf.shelfId} />
        </aside>
      )}
      {panel === 'guestbook' && (
        <aside className="s3d-panel s3d-panel-wide" aria-label="방명록">
          <Guestbook shelfId={shelf.shelfId} />
        </aside>
      )}
      {panel === 'login' && !isMember && (
        <aside className="s3d-panel" aria-label="로그인">
          <LoginPanel />
        </aside>
      )}
      {panel === 'book' && focusItem && (
        <aside className="s3d-panel s3d-panel-wide" aria-label="책 정보">
          <ShelfBookView key={focusItem.shelfBookId} item={focusItem} mine={shelf.mine} onClose={() => setPanel(null)} />
        </aside>
      )}

      {books.length === 0 && !focusing && (
        <div className="s3d-empty">
          <p>아직 꽂힌 책이 없습니다.</p>
        </div>
      )}

      {/* 키보드·스크린리더: 보이지 않는 책 목록. 탭 키로 오면 나타나고, 고르면 크게 보기가 열린다 */}
      {books.length > 0 && (
        <nav className="s3d-booklist" aria-label="책장의 책 목록">
          <p className="s3d-booklist-title">책장의 책 ({books.length}권)</p>
          <ul>
            {books.map((b) => (
              <li key={b.shelfBookId}>
                <button type="button" aria-pressed={focus?.id === b.shelfBookId} onClick={() => openBook(b.shelfBookId)}>
                  {b.book.title}
                  <small>{readStatusLabel(b.readStatus)}</small>
                </button>
              </li>
            ))}
          </ul>
        </nav>
      )}

      {zoomed && !focusing && (
        <button type="button" className="s3d-btn s3d-zoom-out" onClick={() => setZoomed(false)}>
          <ArrowLeft className="bt-icon" aria-hidden="true" />방 전체 보기
        </button>
      )}

      {focusItem && !focus.closing && (
        <div className="s3d-focus" role="dialog" aria-label={`${focusItem.book.title} 크게 보기`}>
          <p className="s3d-focus-hint" aria-live="polite">
            {focus.open ? '책을 누르면 덮입니다' : `「${focusItem.book.title}」 · 책을 누르면 펼쳐집니다`}
          </p>
          <div className="s3d-focus-bar">
            <div className="s3d-focus-row">
              <button type="button" className="s3d-btn s3d-btn-primary" onClick={() => setFocus((f) => ({ ...f, open: !f.open }))}>
                <BookOpen className="bt-icon" aria-hidden="true" />
                {focus.open ? '덮기' : '펼치기'}
              </button>
              {focus.open && notePages > 1 && (
                <span className="s3d-pager">
                  <button type="button" className="s3d-btn" aria-label="이전 쪽" disabled={notePage === 0} onClick={() => setNotePage((p) => Math.max(0, p - 1))}>
                    <ChevronLeft className="bt-icon" aria-hidden="true" />
                  </button>
                  {Math.min(notePage, notePages - 1) + 1}/{notePages}
                  <button
                    type="button"
                    className="s3d-btn"
                    aria-label="다음 쪽"
                    disabled={notePage >= notePages - 1}
                    onClick={() => setNotePage((p) => Math.min(notePages - 1, p + 1))}
                  >
                    <ChevronRight className="bt-icon" aria-hidden="true" />
                  </button>
                </span>
              )}
              <button type="button" className="s3d-btn" aria-pressed={panel === 'book'} onClick={() => togglePanel('book')}>
                책 정보 · 내 서재에 담기
              </button>
              {focusItem.book.isbn13 && (
                <Link className="s3d-btn" to={`/books/${focusItem.book.isbn13}`}>
                  책 상세
                </Link>
              )}
              <button type="button" className="s3d-btn s3d-btn-quiet" onClick={closeBook}>
                <X className="bt-icon" aria-hidden="true" />
                닫기 (Esc)
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  )
}
