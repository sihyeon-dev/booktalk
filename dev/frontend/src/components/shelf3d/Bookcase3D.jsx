import { Canvas, useFrame, useThree } from '@react-three/fiber'
import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import * as THREE from 'three'
import { Books } from './Books'
import { FocusBook } from './FocusBook'
import { Bookend, Furniture } from './Furniture'
import { PlacedItems } from './Items3D'
import { PlacementLayer } from './PlacementLayer'
import { Room } from './Room'
import { BACK_Z, fovFor, furnitureSpec, furnitureZ, homeView, layoutBooks, zoomView } from './roomSpec'
import { fontsReady, rng } from './textures'

const noop = () => {}

const easeOutBack = (t) => {
  const c1 = 1.70158
  const c3 = c1 + 1
  return 1 + c3 * Math.pow(t - 1, 3) + c1 * Math.pow(t - 1, 2)
}

/** 방 전체 ↔ 가구 확대 시점 사이를 부드럽게 옮긴다. 시점은 사용자가 돌리거나 확대하지 않는다(shelf-3d.md 2장) */
function CameraRig({ spec, zoomed }) {
  const size = useThree((s) => s.size)
  const look = useRef(null)
  const goal = useMemo(() => {
    const aspect = size.width / Math.max(1, size.height)
    const v = zoomed ? zoomView(spec, aspect) : homeView(aspect)
    return { pos: new THREE.Vector3(...v.pos), look: new THREE.Vector3(...v.look), fov: fovFor(aspect) }
  }, [spec, zoomed, size.width, size.height])

  useFrame(({ camera }, dt) => {
    if (camera.fov !== goal.fov) {
      camera.fov = goal.fov
      camera.updateProjectionMatrix()
    }
    if (!look.current) {
      camera.position.copy(goal.pos)
      look.current = goal.look.clone()
    }
    const k = 1 - Math.pow(0.015, Math.min(dt, 0.05))
    camera.position.lerp(goal.pos, k)
    look.current.lerp(goal.look, k)
    camera.lookAt(look.current)
  })
  return null
}

/** 단계가 오를 때 터지는 작은 조각 */
function Burst({ seed, origin }) {
  const group = useRef(null)
  const parts = useMemo(() => {
    // 같은 seed면 같은 모양(그릴 때마다 바뀌지 않게 의사 난수)
    const rand = rng(seed * 7919)
    return Array.from({ length: 40 }, (_, i) => ({
      color: ['#2e4a6b', '#7a2e3a', '#2f5d50', '#c9a24a', '#e8622c', '#f2c14e'][i % 6],
      v: new THREE.Vector3((rand() - 0.5) * 3.4, 2 + rand() * 2.6, rand() * 2.4),
    }))
  }, [seed])
  const life = useRef(1.4)
  useEffect(() => {
    life.current = 1.4
    group.current?.children.forEach((m) => m.position.set(0, 0, 0))
  }, [seed])
  useFrame((_, dt) => {
    if (!group.current || life.current <= 0) return
    life.current -= dt
    group.current.children.forEach((m, i) => {
      const v = parts[i].v
      v.y -= 6 * dt
      m.position.addScaledVector(v, dt)
      m.rotation.x += dt * 4
      m.scale.setScalar(Math.max(0, life.current / 1.4))
    })
    group.current.visible = life.current > 0
  })
  return (
    <group ref={group} position={origin}>
      {parts.map((p, i) => (
        <mesh key={i}>
          <boxGeometry args={[0.05, 0.05, 0.05]} />
          <meshStandardMaterial color={p.color} roughness={0.5} />
        </mesh>
      ))}
    </group>
  )
}

/** 가구 무리(가구 + 책 + 북엔드). 단계가 바뀌면 커지는 효과(easeOutBack) */
function FurnitureGroup({ spec, children, onFurnitureClick }) {
  const group = useRef(null)
  const grow = useRef(1)
  const lastKind = useRef(spec.kind)
  useEffect(() => {
    if (lastKind.current !== spec.kind) {
      grow.current = 0
      lastKind.current = spec.kind
    }
  }, [spec.kind])
  useFrame((_, dt) => {
    if (grow.current >= 1 || !group.current) return
    grow.current = Math.min(1, grow.current + dt / 0.75)
    group.current.scale.setScalar(Math.max(0.01, easeOutBack(grow.current)))
  })
  return (
    <group ref={group} position={[0, 0, furnitureZ(spec)]}>
      <Furniture
        spec={spec}
        onClick={onFurnitureClick}
        onPointerOver={() => (document.body.style.cursor = 'zoom-in')}
        onPointerOut={() => (document.body.style.cursor = '')}
      />
      {children}
    </group>
  )
}

/** 메인 카메라로 책의 화면 위치(-1~1)를 잰다. 크게 보기 책이 거기서 나오고 거기로 돌아간다 */
function Projector({ apiRef, bookRefs }) {
  const camera = useThree((s) => s.camera)
  useEffect(() => {
    apiRef.current = (id) => {
      const obj = bookRefs.current.get(id)
      if (!obj) return null
      const p = new THREE.Vector3()
      obj.getWorldPosition(p)
      p.project(camera)
      return [p.x, p.y]
    }
  }, [apiRef, bookRefs, camera])
  return null
}

/**
 * 3D 책장(W-11). 2D Bookcase와 같은 props(books, selectedId, onSelect, onMove, moveDisabled)를 받고,
 * 방·시점·크게 보기에 필요한 값을 더 받는다. 책 순서 옮기기는 크게 보기의 앞으로·뒤로 버튼이 onMove를 부른다.
 *
 * @param focus 크게 보는 책 { id, open, closing, intro } | null (selectedId와 같은 책)
 * @param placedItems 방에 놓인 아이템(지금 단계에 맞춘 좌표, placement.settlePlacements)
 * @param placing 아이템 놓기 모드(PlacementLayer) | null. 켜져 있으면 책·가구·아이템을 눌러도 반응하지 않는다
 */
export function Bookcase3D({
  books,
  selectedId,
  onSelect,
  stage,
  zoomed,
  onZoom,
  focus,
  notes,
  notePage,
  onFocusToggle,
  onFocusOutside,
  onFocusClosed,
  onIntroDone,
  landingId,
  placedItems,
  onPickItem,
  placing = null,
  shelfName,
  growSeq,
  onContextLost,
}) {
  const [fontsKey, setFontsKey] = useState(0)
  // 글꼴을 불러온 뒤 글자 텍스처를 다시 그린다. 한글 웹 글꼴은 글자 묶음마다 늦게 내려오므로
  // 캔버스에 처음 쓴 글자의 묶음이 도착할 때마다(loadingdone) 한 번 더 그린다
  useEffect(() => {
    let alive = true
    let timer = null
    const bump = () => {
      clearTimeout(timer)
      timer = setTimeout(() => alive && setFontsKey((k) => k + 1), 120)
    }
    fontsReady.then(bump)
    document.fonts?.addEventListener('loadingdone', bump)
    return () => {
      alive = false
      clearTimeout(timer)
      document.fonts?.removeEventListener('loadingdone', bump)
    }
  }, [])

  const mountedRef = useRef(false)
  useEffect(() => {
    mountedRef.current = true
    return () => {
      mountedRef.current = false
    }
  }, [])

  const spec = useMemo(() => furnitureSpec(stage, books.length), [stage, books.length])
  const { places, bookends } = useMemo(() => layoutBooks(books, spec), [books, spec])
  const bookRefs = useRef(new Map())
  const registerRef = useCallback((id, obj) => {
    if (obj) bookRefs.current.set(id, obj)
    else bookRefs.current.delete(id)
  }, [])
  const projectRef = useRef(() => null)
  const getTarget = useCallback(() => (focus ? projectRef.current(focus.id) : null), [focus])
  const night = placedItems.some((i) => i.code === 'DESK_LAMP')
  const focusItem = focus ? books.find((b) => b.shelfBookId === focus.id) : null
  const focusPlace = focusItem ? places.get(focusItem.shelfBookId) : null
  const getStart = useCallback(
    () => (focus?.intro ? [0, -1.3] : ((focus && projectRef.current(focus.id)) ?? [0, 0])),
    [focus],
  )

  return (
    <Canvas
      shadows={{ type: THREE.PCFShadowMap }}
      dpr={[1, 2]}
      camera={{ fov: 36, near: 0.1, far: 100, position: [0, 1.45, 7] }}
      onCreated={({ gl }) => {
        // 시안과 같은 색 처리(ACES 톤 매핑은 R3F 기본값, 노출만 시안 값으로)
        gl.toneMappingExposure = 1.05
        gl.domElement.addEventListener('webglcontextlost', (e) => {
          e.preventDefault()
          // 화면을 떠나며(2D 전환 등) 캔버스가 지워질 때도 이 이벤트가 오므로, 떠난 뒤의 것은 무시한다
          if (mountedRef.current) onContextLost?.()
        })
      }}
      onPointerMissed={() => {
        if (zoomed && !focus && !placing) onZoom(false)
      }}
      aria-hidden="true"
    >
      <color attach="background" args={['#e8e1d6']} />
      <CameraRig spec={spec} zoomed={zoomed} />
      <Projector apiRef={projectRef} bookRefs={bookRefs} />
      <Room night={night} />
      <FurnitureGroup
        spec={spec}
        onFurnitureClick={(e) => {
          if (placing) return
          e.stopPropagation()
          if (!zoomed) onZoom(true)
        }}
      >
        {bookends.map((b, i) => (
          <Bookend key={i} position={[b.x, b.y, b.z]} />
        ))}
        <Books
          books={books}
          places={places}
          focusedId={focus && !focus.intro ? selectedId : focus?.intro ? focus.id : null}
          landingId={landingId}
          fontsKey={fontsKey}
          onSelect={placing ? noop : onSelect}
          registerRef={registerRef}
        />
      </FurnitureGroup>
      <PlacedItems items={placedItems} night={night} shelfName={shelfName} onPick={placing ? undefined : onPickItem} hiddenId={placing?.itemId} />
      {placing && <PlacementLayer placing={placing} spec={spec} night={night} shelfName={shelfName} />}
      {growSeq > 0 && <Burst seed={growSeq} origin={[0, 1.3, BACK_Z + 0.9]} />}
      {focusItem && focusPlace && (
        <FocusBook
          key={`${focusItem.shelfBookId}-${focus.intro ? 'intro' : 'view'}`}
          item={focusItem}
          size={focusPlace.size}
          open={focus.open}
          closing={focus.closing}
          intro={focus.intro}
          getStart={getStart}
          notes={notes}
          notePage={notePage}
          fontsKey={fontsKey}
          getTarget={getTarget}
          onToggle={onFocusToggle}
          onOutside={onFocusOutside}
          onClosed={onFocusClosed}
          onIntroDone={onIntroDone}
        />
      )}
    </Canvas>
  )
}
