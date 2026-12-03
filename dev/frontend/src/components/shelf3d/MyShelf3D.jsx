import { ArrowLeft, ArrowRight, BarChart3, BookOpen, ChevronLeft, ChevronRight, Compass, NotebookPen, Plus, RotateCcw, RotateCw, X } from 'lucide-react'
import { useCallback, useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router'
import { createNote, listNotes } from '../../api/notes'
import { Modal } from '../Modal'
import { BookNotes } from '../note/BookNotes'
import { NoteForm } from '../note/NoteForm'
import { NoteList } from '../note/NoteList'
import { RereadGuide } from '../note/RereadGuide'
import { RemoveButton, ReviewForm } from '../shelf/BookPanel'
import { CoverModal } from '../shelf/CoverEditor'
import { imageFromClipboard } from '../shelf/photoFile'
import { PhotoBookModal } from '../shelf/PhotoBookModal'
import { itemGlyph, lockHint, stageLabel, withObjectParticle } from '../shelf/decorView'
import { ReadingStats } from '../shelf/ReadingStats'
import { ShelfStats, VisibilityToggle } from '../shelf/ShelfHeaderParts'
import { READ_STATUSES, readStatusLabel, statsKey } from '../shelf/shelfFormat'
import { StageProgress } from '../shelf/StageProgress'
import { useToast } from '../toastContext'
import { Bookcase3D } from './Bookcase3D'
import { findFreeSpot, fitPlacement, GRID, isRotatable, settlePlacements, SURFACE_LABELS, SURFACE_OF } from './placement'
import { furnitureSpec } from './roomSpec'
import { notesPageTexture } from './textures'
import '../../styles/note.css'
import '../../styles/shelf3d.css'

const STAGE_LEVEL = { DESK: 1, SMALL_SHELF: 2, LIBRARY: 3 }

/** 펼친 쪽에 노트가 몇 쪽인지(쪽 넘김 버튼용). 텍스처를 한 번 그려 재고 버린다 */
function countNotePages(notes) {
  if (!Array.isArray(notes) || notes.length === 0) return 1
  const r = notesPageTexture(notes, 0)
  r.texture.dispose()
  return r.pageCount
}

/**
 * 3D 내 서재 화면(W-11, shelf-3d.md). 화면 전체가 고정 시점의 방 하나이고, 메뉴는 오른쪽 위 버튼, 아래 가운데는 보관함.
 * 데이터·바꾸는 동작은 2D 화면과 같은 useMyShelf(shelf)·useShelfItems(shelfItems)를 그대로 쓴다.
 * 기존 기능 대응은 shelf-3d.md 4장 표: 책 추가·상태·완독·한줄평·표지·순서·빼기·노트·재독 가이드·공개 설정·통계·해금 알림·키보드.
 */
export default function MyShelf3D({ shelf, shelfItems, initialPanel = null, onContextLost }) {
  const { showToast } = useToast()
  const { books } = shelf
  const decor = shelf.shelf.decor
  const [zoomed, setZoomed] = useState(false)
  const [focus, setFocus] = useState(null) // { id, open, closing, intro }
  const [panel, setPanel] = useState(initialPanel) // 'shelf' | 'stats' | 'notes'
  const [dialog, setDialog] = useState(null) // 'add' | 'review' | 'cover' | 'memo' | 'allNotes' | 'guide'
  const [pastedPhoto, setPastedPhoto] = useState(null) // 방에서 Ctrl+V로 붙여 넣은 표지 사진(책 등록 창을 연다)
  const [busy, setBusy] = useState(false)
  const [landingId, setLandingId] = useState(null)
  const [notesState, setNotesState] = useState({ key: null, list: null })
  const [notesSeq, setNotesSeq] = useState(0)
  const [notePage, setNotePage] = useState(0)
  const [pickedItemId, setPickedItemId] = useState(null)
  const [draft, setDraft] = useState(null) // 놓을 곳 미리보기 { itemId, x, y, z, rotation, area }
  const [growSeq, setGrowSeq] = useState(0)
  const [lastStage, setLastStage] = useState(decor.stage)

  const position = focus ? books.findIndex((b) => b.shelfBookId === focus.id) : -1
  const focusItem = position >= 0 ? books[position] : null
  const workId = focusItem?.book.workId
  const notesKey = workId ? `${workId}#${notesSeq}` : null
  const notes = notesState.key === notesKey ? notesState.list : null
  const notePages = useMemo(() => countNotePages(notes), [notes])

  // 단계가 오르면 가구가 커지는 효과와 조각 터짐(단계는 내려가지 않음, prd 4.4)
  if (decor.stage !== lastStage) {
    setLastStage(decor.stage)
    if ((STAGE_LEVEL[decor.stage] ?? 0) > (STAGE_LEVEL[lastStage] ?? 0)) setGrowSeq((n) => n + 1)
  }

  // 크게 본 책의 독서 노트(오른쪽 쪽). 노트를 쓰거나 고치면 notesSeq를 올려 다시 받는다
  useEffect(() => {
    if (!notesKey || focus?.intro) return
    const controller = new AbortController()
    listNotes({ workId, size: 50 }, { signal: controller.signal })
      .then((data) => setNotesState({ key: notesKey, list: data.items }))
      .catch((e) => {
        if (!controller.signal.aborted) setNotesState({ key: notesKey, list: e.status === 401 ? [] : 'error' })
      })
    return () => controller.abort()
  }, [notesKey, workId, focus?.intro])

  // 크게 보던 책을 다른 곳(다른 창)에서 뺐으면 닫는다
  if (focus && !focusItem) setFocus(null)

  const openBook = useCallback((id) => {
    setPanel(null)
    setPickedItemId(null)
    setNotePage(0)
    setFocus((f) => (f?.intro ? f : { id, open: false, closing: false, intro: false }))
  }, [])

  const closeBook = useCallback(() => {
    setFocus((f) => (f && !f.intro ? { ...f, open: false, closing: true } : f))
  }, [])

  function run(action) {
    if (busy) return
    setBusy(true)
    Promise.resolve(action()).finally(() => setBusy(false))
  }

  function changeStatus(status) {
    if (!focusItem || status === focusItem.readStatus) return
    const label = readStatusLabel(status)
    run(() =>
      shelf.updateBook(focusItem.shelfBookId, { readStatus: status }, status === 'DONE' ? '완독을 기록했습니다.' : `'${label}'(으)로 바꿨습니다.`),
    )
  }

  async function removeFocused() {
    const id = focusItem.shelfBookId
    const ok = await shelf.removeBook(id)
    if (ok) setFocus(null)
  }

  async function saveMemo(body) {
    try {
      await createNote({ workId, ...body })
    } catch (e) {
      if (!e.errors?.length) showToast(e.message, 'error')
      throw e
    }
    setDialog(null)
    setNotesSeq((n) => n + 1)
    showToast('독서 노트를 남겼습니다.')
  }

  // 등록 창을 열지 않고 방에서 Ctrl+V로 이미지를 붙여 넣어도 책 등록 창이 열린다(shelf-3d.md 5.2 흐름 2)
  useEffect(() => {
    if (dialog) return undefined
    function onPaste(event) {
      const image = imageFromClipboard(event)
      if (!image) return
      event.preventDefault()
      setPastedPhoto(image)
      setDialog('add')
    }
    document.addEventListener('paste', onPaste)
    return () => document.removeEventListener('paste', onPaste)
  }, [dialog])

  // Esc는 한 단계씩 뒤로: 크게 보기 → 보관함 고르기 → 패널 → 확대 → 방 전체. 팝업이 열려 있으면 팝업이 먼저 닫는다
  useEffect(() => {
    function onKey(e) {
      if (e.key !== 'Escape' || dialog || document.querySelector('.app-modal')) return
      if (focus) closeBook()
      else if (pickedItemId != null) setPickedItemId(null)
      else if (panel) setPanel(null)
      else if (zoomed) setZoomed(false)
    }
    document.addEventListener('keydown', onKey)
    return () => document.removeEventListener('keydown', onKey)
  }, [dialog, focus, pickedItemId, panel, zoomed, closeBook])

  // 해금 알림: 방 위쪽 알림 + 새 아이템 칸 강조(shelf-3d.md 4장). 확인을 누르면 지운다
  const unlocked = shelf.unlocked
  const newItemIds = new Set((unlocked?.items ?? []).map((i) => i.itemId))

  // 아이템 자유 배치(shelf-3d.md 6.2): 저장된 좌표를 지금 단계의 방에 맞춰 그리고, 고른 아이템은 미리보기로 옮긴다
  const spec = useMemo(() => furnitureSpec(decor.stage, books.length), [decor.stage, books.length])
  const placedRaw = shelfItems.loaded ? shelfItems.placedItems : decor.placedItems
  const placed = useMemo(() => settlePlacements(placedRaw, spec), [placedRaw, spec])
  const picked = shelfItems.items.find((i) => i.itemId === pickedItemId && i.unlocked) ?? null
  const surface = picked ? SURFACE_OF[picked.slotType] : null
  const others = useMemo(() => placed.filter((i) => i.itemId !== pickedItemId), [placed, pickedItemId])
  const fit = picked && draft?.itemId === picked.itemId ? fitPlacement({ surface, code: picked.code, ...draft }, spec, others) : null

  /** 아이템 고르기: 놓여 있던 것은 그 자리에서, 보관함에 있던 것은 그 면의 빈 곳에서 미리보기를 시작한다 */
  function pickItem(id) {
    if (id === pickedItemId) {
      setPickedItemId(null)
      return
    }
    const item = shelfItems.items.find((i) => i.itemId === id)
    if (!item) return
    const where = SURFACE_OF[item.slotType]
    const current = placed.find((i) => i.itemId === id)?.placement
    const spot = current ?? findFreeSpot({ surface: where, code: item.code }, spec, placed.filter((i) => i.itemId !== id))
    setPickedItemId(id)
    setDraft(spot ? { itemId: id, x: spot.x, y: spot.y, z: spot.z, rotation: spot.rotation ?? 0, area: spot.area } : null)
  }

  async function savePlacement(target) {
    if (!picked || busy) return
    if (target && !target.valid) return
    setBusy(true)
    try {
      await shelfItems.place(
        picked.itemId,
        target ? { surface, x: target.x, y: target.y, z: target.z, rotation: target.rotation } : null,
      )
      showToast(target ? `${withObjectParticle(picked.name)} 놓았습니다.` : `${withObjectParticle(picked.name)} 보관함에 넣었습니다.`)
      setPickedItemId(null)
    } catch (e) {
      if (e.status !== 401) showToast(e.message, 'error')
    } finally {
      setBusy(false)
    }
  }

  function rotateDraft(step) {
    setDraft((d) => (d ? { ...d, rotation: (((d.rotation ?? 0) + step) % 360 + 360) % 360 } : d))
  }

  /** 방에서 마우스·손가락이 닿은 곳(PlacementLayer). 마우스로 누르면 바로 놓고, 터치는 미리보기만 옮긴다 */
  function pointAt(point, { area, commit }) {
    if (!picked) return
    const next = { itemId: picked.itemId, ...point, rotation: draft?.rotation ?? 0, area }
    setDraft(next)
    if (commit) {
      const target = fitPlacement({ surface, code: picked.code, ...next }, spec, others)
      if (target?.valid) savePlacement(target)
      else if (target) showToast(`여기에는 놓을 수 없습니다. ${target.reason}.`, 'error')
    }
  }

  // 놓기 키보드: 화살표로 한 칸씩 옮기고 R로 돌리고 Enter로 놓는다(버튼·입력칸에 있을 때는 그쪽 동작)
  useEffect(() => {
    if (!picked || dialog) return
    function onKey(e) {
      const tag = e.target.tagName
      if (tag === 'INPUT' || tag === 'TEXTAREA' || document.querySelector('.app-modal')) return
      const onButton = tag === 'BUTTON' || tag === 'A'
      const step = GRID[surface]
      const moves = {
        ArrowLeft: surface === 'WINDOW' ? ['z', step] : ['x', -step],
        ArrowRight: surface === 'WINDOW' ? ['z', -step] : ['x', step],
        ArrowUp: surface === 'WALL' ? ['y', step] : surface === 'WINDOW' ? null : ['z', -step],
        ArrowDown: surface === 'WALL' ? ['y', -step] : surface === 'WINDOW' ? null : ['z', step],
      }
      if (e.key in moves) {
        e.preventDefault()
        const m = moves[e.key]
        if (m && fit) setDraft((d) => ({ ...d, x: fit.x, y: fit.y, z: fit.z, area: fit.area, [m[0]]: fit[m[0]] + m[1] }))
      } else if ((e.key === 'r' || e.key === 'R') && isRotatable(surface)) {
        rotateDraft(e.shiftKey ? -45 : 45)
      } else if (e.key === 'Enter' && !onButton && fit?.valid) {
        e.preventDefault()
        savePlacement(fit)
      }
    }
    document.addEventListener('keydown', onKey)
    return () => document.removeEventListener('keydown', onKey)
  })

  const placing = picked && fit ? { itemId: picked.itemId, code: picked.code, surface, fit, onPoint: pointAt } : null

  const focusing = Boolean(focus)
  const classes = ['s3d', zoomed && 's3d-zoomed', focusing && 's3d-focusing', placing && 's3d-placing'].filter(Boolean).join(' ')

  return (
    <div className={classes}>
      <div className="s3d-canvas">
        <Bookcase3D
          books={books}
          selectedId={focus?.id ?? null}
          onSelect={openBook}
          onMove={shelf.reorder}
          moveDisabled={shelf.savingOrder}
          stage={decor.stage}
          zoomed={zoomed}
          onZoom={(z) => {
            setZoomed(z)
            if (z) setPickedItemId(null)
            if (z) setPanel(null)
          }}
          focus={focus}
          notes={notes}
          notePage={Math.min(notePage, notePages - 1)}
          onFocusToggle={() => setFocus((f) => (f ? { ...f, open: !f.open } : f))}
          onFocusOutside={closeBook}
          onFocusClosed={() => setFocus(null)}
          onIntroDone={() => {
            const id = focus?.id
            setFocus(null)
            setLandingId(id)
            const book = books.find((b) => b.shelfBookId === id)
            if (book) showToast(`${withObjectParticle(book.book.title)} ${decor.stage === 'DESK' ? '책상에 넣었습니다.' : '책장에 꽂았습니다.'}`)
          }}
          landingId={landingId}
          placedItems={placed}
          onPickItem={shelfItems.loaded ? pickItem : undefined}
          placing={placing}
          shelfName={`${shelf.shelf.nickname}의 서재`}
          growSeq={growSeq}
          onContextLost={onContextLost}
        />
      </div>

      {/* 3D 모드는 앱 헤더를 숨기므로 홈으로 가는 길을 여기 둔다. 서재 탐색은 오른쪽 위 메뉴의 "서재 탐색" 버튼(2026-12-03 사용자 결정으로 다시 넣음) */}
      <div className="s3d-top-left">
        <Link className="s3d-home" to="/" aria-label="북톡 홈으로">
          <span className="bt-logo-mark" aria-hidden="true">
            <i />
            <i />
            <i />
          </span>
          홈
        </Link>
      </div>

      <nav className="s3d-actions" aria-label="서재 메뉴">
        <button type="button" className="s3d-btn s3d-btn-primary" onClick={() => setDialog('add')}>
          <Plus className="bt-icon" aria-hidden="true" />책 등록
        </button>
        <button type="button" className="s3d-btn" aria-pressed={panel === 'shelf'} onClick={() => setPanel((p) => (p === 'shelf' ? null : 'shelf'))}>
          내 서재 <span className="s3d-lv">{stageLabel(decor.stage)}</span>
        </button>
        <button type="button" className="s3d-btn" aria-pressed={panel === 'stats'} onClick={() => setPanel((p) => (p === 'stats' ? null : 'stats'))}>
          <BarChart3 className="bt-icon" aria-hidden="true" />독서 통계
        </button>
        <button type="button" className="s3d-btn" aria-pressed={panel === 'notes'} onClick={() => setPanel((p) => (p === 'notes' ? null : 'notes'))}>
          <NotebookPen className="bt-icon" aria-hidden="true" />독서 노트
        </button>
        <Link className="s3d-btn" to="/shelves">
          <Compass className="bt-icon" aria-hidden="true" />서재 탐색
        </Link>
      </nav>

      {panel === 'shelf' && (
        <aside className="s3d-panel" aria-label="내 서재 정보">
          <div className="s3d-panel-head">
            <h2>내 서재</h2>
            <span className="s3d-count">{books.length}권</span>
          </div>
          <StageProgress decor={decor} />
          <ShelfStats stats={shelf.shelf.stats} />
          <div className="s3d-panel-row">
            <span className="bt-label">공개 설정</span>
            <VisibilityToggle isPublic={shelf.shelf.isPublic} onChange={shelf.changeVisibility} />
          </div>
        </aside>
      )}
      {panel === 'stats' && (
        <aside className="s3d-panel s3d-panel-wide" aria-label="독서 통계">
          <ReadingStats refreshKey={statsKey(shelf.shelf.stats)} />
        </aside>
      )}
      {panel === 'notes' && (
        <aside className="s3d-panel s3d-panel-wide" aria-label="독서 노트">
          <div className="s3d-panel-head">
            <h2>독서 노트</h2>
          </div>
          <NoteList showBook empty="아직 남긴 노트가 없습니다. 책을 눌러 펼친 뒤 첫 메모를 남겨 보세요." onChanged={() => setNotesSeq((n) => n + 1)} />
        </aside>
      )}

      {unlocked && (
        <div className="s3d-unlock" role="status">
          <div>
            {unlocked.stage && (
              <p>
                서재가 <b>{stageLabel(unlocked.stage)}</b>으로 커졌습니다.
              </p>
            )}
            {unlocked.items?.length > 0 && (
              <p>
                새 아이템:{' '}
                {unlocked.items.map((i) => (
                  <span key={i.itemId} className="s3d-unlock-item">
                    {itemGlyph(i.code)} {i.name}
                  </span>
                ))}{' '}
                · 보관함에서 골라 놓아 보세요.
              </p>
            )}
          </div>
          <button type="button" className="s3d-btn" onClick={shelf.dismissUnlocked}>
            확인
          </button>
        </div>
      )}

      {books.length === 0 && !focusing && (
        <div className="s3d-empty">
          <p>책상이 비어 있습니다. 읽은 책, 읽고 있는 책, 읽고 싶은 책을 놓아 보세요.</p>
          <button type="button" className="s3d-btn s3d-btn-primary" onClick={() => setDialog('add')}>
            첫 책 담기
          </button>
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

      {!zoomed && !focusing && (
        <ItemBar
          items={shelfItems.items}
          loaded={shelfItems.loaded}
          error={shelfItems.error}
          decor={decor}
          pickedId={pickedItemId}
          newIds={newItemIds}
          onPick={pickItem}
        />
      )}

      {picked && !focusing && (
        <div className="s3d-place" role="dialog" aria-label={`${picked.name} 놓기`}>
          <p className="s3d-place-title">
            {itemGlyph(picked.code)} {picked.name} <small>{SURFACE_LABELS[surface]}에 놓는 물건</small>
          </p>
          {fit ? (
            <>
              <p className="s3d-place-hint">
                방에서 놓을 곳을 누르세요. {isRotatable(surface) ? '화살표 키로 한 칸씩 옮기고 R 키로 돌립니다.' : '화살표 키로 한 칸씩 옮깁니다.'}
              </p>
              <p className={`s3d-place-state${fit.valid ? '' : ' s3d-place-bad'}`} aria-live="polite">
                {fit.valid ? '여기에 놓을 수 있습니다' : `놓을 수 없음: ${fit.reason}`}
              </p>
            </>
          ) : (
            <p className="s3d-place-hint">지금 방에는 이 물건을 놓을 빈 곳이 없습니다. 다른 물건을 옮기거나 보관함에 넣어 보세요.</p>
          )}
          <div className="s3d-place-foot">
            {fit && isRotatable(surface) && (
              <span className="s3d-place-rotate">
                <button type="button" className="s3d-btn" aria-label="왼쪽으로 45도 돌리기" disabled={busy} onClick={() => rotateDraft(-45)}>
                  <RotateCcw className="bt-icon" aria-hidden="true" />
                </button>
                <button type="button" className="s3d-btn" aria-label="오른쪽으로 45도 돌리기" disabled={busy} onClick={() => rotateDraft(45)}>
                  <RotateCw className="bt-icon" aria-hidden="true" />
                </button>
              </span>
            )}
            {fit && (
              <button type="button" className="s3d-btn s3d-btn-primary" disabled={busy || !fit.valid} onClick={() => savePlacement(fit)}>
                여기에 놓기
              </button>
            )}
            {picked.placement && (
              <button type="button" className="s3d-btn" disabled={busy} onClick={() => savePlacement(null)}>
                보관함으로
              </button>
            )}
            <button type="button" className="s3d-btn s3d-btn-quiet" onClick={() => setPickedItemId(null)}>
              취소
            </button>
          </div>
        </div>
      )}

      {focusItem && !focus.intro && !focus.closing && (
        <div className="s3d-focus" role="dialog" aria-label={`${focusItem.book.title} 크게 보기`}>
          <p className="s3d-focus-hint" aria-live="polite">
            {focus.open
              ? `${notes === null ? '노트를 불러오는 중' : Array.isArray(notes) ? `독서 노트 ${notes.length}개` : '노트를 불러오지 못했습니다'} · 책을 누르면 덮입니다`
              : `「${focusItem.book.title}」 · 책을 누르면 펼쳐집니다`}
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
              <div className="bt-sort" role="group" aria-label="읽기 상태">
                {READ_STATUSES.map((s) => (
                  <button key={s.value} type="button" aria-pressed={focusItem.readStatus === s.value} disabled={busy} onClick={() => changeStatus(s.value)}>
                    {s.label}
                  </button>
                ))}
              </div>
              {focusItem.readStatus === 'DONE' && (
                <button type="button" className="s3d-btn" disabled={busy} onClick={() => run(() => shelf.finishBook(focusItem.shelfBookId))}>
                  <RotateCw className="bt-icon" aria-hidden="true" />
                  다시 완독 (+1회)
                </button>
              )}
              <span className="s3d-move">
                <button
                  type="button"
                  className="s3d-btn"
                  aria-label="앞으로"
                  disabled={shelf.savingOrder || position === 0}
                  onClick={() => shelf.reorder(focusItem.shelfBookId, position - 1)}
                >
                  <ArrowLeft className="bt-icon" aria-hidden="true" />
                </button>
                <span aria-live="polite">
                  {position + 1}/{books.length}번째
                </span>
                <button
                  type="button"
                  className="s3d-btn"
                  aria-label="뒤로"
                  disabled={shelf.savingOrder || position === books.length - 1}
                  onClick={() => shelf.reorder(focusItem.shelfBookId, position + 2)}
                >
                  <ArrowRight className="bt-icon" aria-hidden="true" />
                </button>
              </span>
            </div>
            <div className="s3d-focus-row">
              <button type="button" className="s3d-btn" onClick={() => setDialog('memo')}>
                메모 쓰기
              </button>
              <button type="button" className="s3d-btn" onClick={() => setDialog('allNotes')}>
                노트 전체
              </button>
              <button type="button" className="s3d-btn" onClick={() => setDialog('review')}>
                한줄평
              </button>
              <button type="button" className="s3d-btn" onClick={() => setDialog('cover')}>
                표지
              </button>
              <button type="button" className="s3d-btn" onClick={() => setDialog('guide')}>
                재독 가이드
              </button>
              {focusItem.book.isbn13 && (
                <Link className="s3d-btn" to={`/books/${focusItem.book.isbn13}`}>
                  책 상세
                </Link>
              )}
              <RemoveButton busy={busy} onRemove={() => run(removeFocused)} />
              <button type="button" className="s3d-btn s3d-btn-quiet" onClick={closeBook}>
                <X className="bt-icon" aria-hidden="true" />
                닫기 (Esc)
              </button>
            </div>
          </div>
        </div>
      )}

      {dialog === 'add' && (
        <PhotoBookModal
          initialFile={pastedPhoto}
          onClose={() => {
            setDialog(null)
            setPastedPhoto(null)
          }}
          onAdded={(book) => {
            setDialog(null)
            setPastedPhoto(null)
            setZoomed(false)
            setPanel(null)
            shelf.appendBook(book)
            // 사진을 입힌 책이 앞에 섰다가 책상(책장)의 맨 끝 자리로 날아가 꽂힌다(shelf-3d.md 5.2 흐름 4)
            setFocus({ id: book.shelfBookId, open: false, closing: false, intro: true })
            showToast('표지를 입혔어요. 서재에 넣었습니다.')
          }}
        />
      )}
      {focusItem && dialog === 'review' && (
        <Modal title={`한줄평 · ${focusItem.book.title}`} onClose={() => setDialog(null)} busy={busy}>
          <ReviewForm
            saved={focusItem.oneLineReview ?? ''}
            busy={busy}
            onSave={(review) =>
              run(async () => {
                const ok = await shelf.updateBook(
                  focusItem.shelfBookId,
                  { oneLineReview: review },
                  review.trim() ? '한줄평을 저장했습니다.' : '한줄평을 지웠습니다.',
                )
                if (ok) setDialog(null)
              })
            }
          />
        </Modal>
      )}
      {focusItem && dialog === 'cover' && (
        <CoverModal item={focusItem} onUpdate={shelf.updateBook} onUpload={shelf.uploadCover} onClose={() => setDialog(null)} />
      )}
      {focusItem && dialog === 'memo' && (
        <Modal title={`메모 쓰기 · ${focusItem.book.title}`} onClose={() => setDialog(null)}>
          <NoteForm submitLabel="남기기" onSubmit={saveMemo} onCancel={() => setDialog(null)} />
        </Modal>
      )}
      {focusItem && dialog === 'allNotes' && (
        <Modal
          title={`독서 노트 · ${focusItem.book.title}`}
          onClose={() => {
            setDialog(null)
            setNotesSeq((n) => n + 1)
          }}
        >
          <BookNotes workId={workId} />
        </Modal>
      )}
      {focusItem && dialog === 'guide' && (
        <Modal title={`재독 가이드 · ${focusItem.book.title}`} onClose={() => setDialog(null)}>
          <RereadGuide key={workId} workId={workId} />
        </Modal>
      )}
    </div>
  )
}

/** 아래 가운데 작은 보관함: 열린 아이템(놓인 것은 점 표시)과 잠긴 아이템(열리는 권수). 고르면 방에서 놓을 곳을 고른다 */
function ItemBar({ items, loaded, error, decor, pickedId, newIds, onPick }) {
  if (error) {
    return (
      <section className="s3d-itembar" aria-label="꾸미기 보관함">
        <span className="s3d-itembar-title">보관함</span>
        <span className="s3d-itembar-note">아이템을 불러오지 못했습니다</span>
      </section>
    )
  }
  if (!loaded) return null
  return (
    <section className="s3d-itembar" aria-label="꾸미기 보관함">
      <span className="s3d-itembar-title">보관함</span>
      <ul className="s3d-slots">
        {items.map((item) => (
          <li key={item.itemId}>
            {item.unlocked ? (
              <button
                type="button"
                className={`s3d-slot${newIds.has(item.itemId) ? ' s3d-slot-new' : ''}`}
                aria-pressed={pickedId === item.itemId}
                title={item.placement ? `${item.name} (놓여 있음)` : item.name}
                onClick={() => onPick(item.itemId)}
              >
                <span className="s3d-slot-glyph" aria-hidden="true">
                  {itemGlyph(item.code)}
                </span>
                <span className="s3d-slot-name">{item.name}</span>
                {item.placement && <i className="s3d-slot-dot" aria-label="놓여 있음" />}
              </button>
            ) : (
              <span className="s3d-slot s3d-slot-locked" title={`${item.name}: ${lockHint(item, decor)} 열립니다`}>
                <span className="s3d-slot-glyph" aria-hidden="true">
                  {itemGlyph(item.code)}
                </span>
                <span className="s3d-slot-name">{item.name}</span>
                <em>{item.unlockValue}권</em>
              </span>
            )}
          </li>
        ))}
      </ul>
    </section>
  )
}
