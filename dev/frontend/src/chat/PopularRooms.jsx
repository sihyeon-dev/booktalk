import { ChevronLeft, ChevronRight, Pause, Play } from 'lucide-react'
import { useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react'
import { listRooms } from '../api/rooms'
import { RoomCard } from './RoomCard'

const ROOM_LIMIT = 5
const ROTATION_INTERVAL_MS = 4000
const REDUCED_MOTION = '(prefers-reduced-motion: reduce)'

export function PopularRooms() {
  const [rooms, setRooms] = useState([])

  useEffect(() => {
    const controller = new AbortController()
    listRooms({ sort: 'POPULAR', size: ROOM_LIMIT }, { signal: controller.signal })
      .then(({ items }) => {
        if (!controller.signal.aborted) setRooms(items)
      })
      .catch(() => {
        // 이 영역을 불러오지 못해도 일반 대화방 목록은 자체 상태를 보여 준다.
      })
    return () => controller.abort()
  }, [])

  return rooms.length > 0 ? <PopularRoomCarousel rooms={rooms} /> : null
}

function PopularRoomCarousel({ rooms }) {
  const [start, setStart] = useState(0)
  const [columns, setColumns] = useState(3)
  const [playing, setPlaying] = useState(() => !window.matchMedia(REDUCED_MOTION).matches)
  const viewportRef = useRef(null)
  const trackRef = useRef(null)
  const animationRef = useRef(null)
  const visibleCount = Math.min(columns, rooms.length)
  const canRotate = rooms.length > visibleCount

  useLayoutEffect(() => {
    const viewport = viewportRef.current
    const measure = () => {
      const value = getComputedStyle(trackRef.current).getPropertyValue('--popular-columns')
      setColumns(Number(value))
    }
    measure()
    const observer = new ResizeObserver(measure)
    observer.observe(viewport)
    return () => observer.disconnect()
  }, [])

  useLayoutEffect(() => {
    // 순서를 렌더한 뒤 애니메이션의 마지막 위치를 해제해야 같은 카드가 같은 자리에 남는다.
    animationRef.current?.cancel()
    animationRef.current = null
  }, [start])

  useEffect(() => {
    const preference = window.matchMedia(REDUCED_MOTION)
    function handleChange(event) {
      if (event.matches) setPlaying(false)
    }
    preference.addEventListener('change', handleChange)
    return () => {
      preference.removeEventListener('change', handleChange)
      const animation = animationRef.current
      animationRef.current = null
      animation?.cancel()
    }
  }, [])

  const move = useCallback((direction) => {
    if (!canRotate || animationRef.current) return
    const advance = () => setStart((index) => (index + direction + rooms.length) % rooms.length)
    const track = trackRef.current
    if (window.matchMedia(REDUCED_MOTION).matches || typeof track.animate !== 'function') {
      advance()
      return
    }
    const [first, second] = track.children
    const step = second.getBoundingClientRect().left - first.getBoundingClientRect().left
    const animation = track.animate(
      [{ transform: `translateX(${-step}px)` }, { transform: `translateX(${-step * (1 + direction)}px)` }],
      { duration: 300, easing: 'cubic-bezier(.22,.72,.32,1)', fill: 'forwards' },
    )
    animationRef.current = animation
    animation.finished.then(advance, () => {})
  }, [canRotate, rooms.length])

  useEffect(() => {
    if (!canRotate || !playing) return
    const timer = window.setInterval(() => {
      if (!document.hidden && !viewportRef.current.matches(':hover, :focus-within')) move(1)
    }, ROTATION_INTERVAL_MS)
    return () => window.clearInterval(timer)
  }, [canRotate, move, playing, start])

  const firstIndex = canRotate ? (start + rooms.length - 1) % rooms.length : 0
  const orderedRooms = [...rooms.slice(firstIndex), ...rooms.slice(0, firstIndex)]
  const firstVisible = canRotate ? 1 : 0

  return (
    <section className="popular-rooms" aria-labelledby="popular-rooms-title" aria-roledescription="캐러셀">
      <div className="popular-rooms-head">
        <div>
          <h2 id="popular-rooms-title" className="bt-h2">인기 있는 대화방</h2>
          <p className="bt-muted">최근 24시간 대화 기준</p>
        </div>
        {canRotate && (
          <div className="popular-rooms-controls" role="group" aria-label="인기 대화방 이동">
            <button type="button" className="bt-btn" aria-label="이전 대화방" aria-controls="popular-rooms-track" onClick={() => move(-1)}>
              <ChevronLeft className="bt-icon" aria-hidden="true" />
            </button>
            <button type="button" className="bt-btn" aria-label="다음 대화방" aria-controls="popular-rooms-track" onClick={() => move(1)}>
              <ChevronRight className="bt-icon" aria-hidden="true" />
            </button>
            <button
              type="button"
              className="bt-btn"
              aria-label={playing ? '자동 넘김 일시 정지' : '자동 넘김 재생'}
              aria-controls="popular-rooms-track"
              onClick={() => setPlaying((current) => !current)}
            >
              {playing ? <Pause className="bt-icon" aria-hidden="true" /> : <Play className="bt-icon" aria-hidden="true" />}
            </button>
          </div>
        )}
      </div>
      <div className="popular-rooms-viewport" ref={viewportRef}>
        <ul
          id="popular-rooms-track"
          className={canRotate ? 'popular-rooms-track is-rotating' : 'popular-rooms-track'}
          style={{ '--popular-visible': visibleCount }}
          ref={trackRef}
          aria-live={playing && canRotate ? 'off' : 'polite'}
        >
          {orderedRooms.map((room, index) => (
            <li key={room.roomId} inert={index < firstVisible || index >= firstVisible + visibleCount}>
              <RoomCard room={room} />
            </li>
          ))}
        </ul>
      </div>
    </section>
  )
}
