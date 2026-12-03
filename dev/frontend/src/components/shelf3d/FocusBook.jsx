import { Hud, PerspectiveCamera } from '@react-three/drei'
import { useFrame, useThree } from '@react-three/fiber'
import { useEffect, useMemo, useRef } from 'react'
import * as THREE from 'three'
import { useCoverImage } from './useCoverImage'
import { bookColor } from './roomSpec'
import { coverTexture, notesPageTexture, recordPageTexture } from './textures'

const ease = (t) => (t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2)
const H = 1.5
const CT = 0.03 // 표지 두께

function useDisposed(value) {
  useEffect(() => () => value.dispose(), [value])
  return value
}

/**
 * 책 크게 보기·펼침(shelf-3d.md 3장 2·3). 방 위에 따로 그리는 장면(drei Hud)이라 방의 가구에 가리지 않는다.
 * - 처음에 책이 꽂힌 화면 위치(from, -1~1)에서 돌며 화면 앞으로 나오고 뒤는 어두워진다.
 * - open이면 앞표지가 열리며 왼쪽 쪽(독서 기록)과 오른쪽 쪽(독서 노트)이 보인다.
 * - closing이면 다시 자리로 돌아가고 다 돌아가면 onClosed. intro(새로 담은 책)는 잠시 앞에 섰다가 자기 자리로 날아간다.
 * 책을 누르면 onToggle, 어두운 바깥을 누르면 onOutside.
 */
export function FocusBook({ item, size, open, closing, intro, getStart, notes, notePage, fontsKey, getTarget, onToggle, onOutside, onClosed, onIntroDone }) {
  const mainCamera = useThree((s) => s.camera)
  const img = useCoverImage(item)
  const W = H * (size.dp / size.h)
  const T = Math.max(0.16, Math.min(0.28, size.t * (H / size.h)))
  const color = bookColor(item)

  const { title, author } = item.book
  const { spineColor, readStatus, readCount, lastFinishedDate, oneLineReview } = item
  // 바뀐 값이 있을 때만 다시 그린다. fontsKey: 글꼴을 불러온 뒤 한 번 더 그리기
  const front = useDisposed(
    useMemo(() => coverTexture({ book: { title, author }, spineColor }, img, 'large', fontsKey), [title, author, spineColor, img, fontsKey]),
  )
  const record = useDisposed(
    useMemo(
      () => recordPageTexture({ book: { title, author }, readStatus, readCount, lastFinishedDate, oneLineReview }, fontsKey),
      [title, author, readStatus, readCount, lastFinishedDate, oneLineReview, fontsKey],
    ),
  )
  const notesTex = useDisposed(useMemo(() => notesPageTexture(notes, notePage, fontsKey).texture, [notes, notePage, fontsKey]))

  const mats = useMemo(() => {
    const coverM = new THREE.MeshStandardMaterial({ color, roughness: 0.6 })
    const edgeM = new THREE.MeshStandardMaterial({ color: '#efe6d2', roughness: 0.95 })
    const frontM = new THREE.MeshStandardMaterial({ map: front, roughness: 0.6 })
    const leftM = new THREE.MeshStandardMaterial({ map: record, roughness: 0.95 })
    const rightM = new THREE.MeshStandardMaterial({ map: notesTex, roughness: 0.95 })
    return { coverM, edgeM, frontM, leftM, rightM }
  }, [color, front, record, notesTex])
  useEffect(() => () => Object.values(mats).forEach((m) => m.dispose()), [mats])

  const group = useRef(null)
  const pivot = useRef(null)
  const dim = useRef(null)
  const cam = useRef(null)
  const s = useRef(null)
  if (s.current === null) {
    const [fx, fy] = getStart()
    s.current = { t: 0, open: 0, hold: 0, from: new THREE.Vector2(fx, fy), done: false, leaving: false, time: 0 }
  }

  // 닫기 시작할 때 책이 돌아갈 화면 위치를 다시 잰다(그사이 시점이 바뀌었을 수 있음)
  useEffect(() => {
    if (!closing) return
    const p = getTarget()
    if (p) s.current.from.set(p[0], p[1])
  }, [closing, getTarget])

  useFrame((_, dt) => {
    const st = s.current
    st.time += dt
    const leaving = closing || st.leaving
    st.t = THREE.MathUtils.clamp(st.t + (leaving ? -1 : 1) * (dt / (intro ? 0.8 : 0.55)), 0, 1)
    st.open = THREE.MathUtils.clamp(st.open + (open && !leaving ? 1 : -1) * (dt / 0.7), 0, 1)
    if (intro && !leaving && st.t === 1) {
      st.hold += dt
      if (st.hold > 1.6) {
        const p = getTarget()
        if (p) st.from.set(p[0], p[1])
        st.leaving = true
      }
    }
    if (leaving && st.t === 0 && !st.done) {
      st.done = true
      if (intro) onIntroDone()
      else onClosed()
      return
    }
    const c = cam.current
    if (!c || !group.current) return
    c.fov = mainCamera.fov
    c.aspect = mainCamera.aspect
    c.updateProjectionMatrix()
    const e = ease(st.t)
    const o = ease(st.open)
    const tanH = Math.tan(THREE.MathUtils.degToRad(c.fov / 2))
    const a = c.aspect
    const dist = Math.max((H * 1.85) / (2 * tanH), (W * 2 + 0.9) / (2 * tanH * a))
    const sx = st.from.x * tanH * a * dist
    const sy = st.from.y * tanH * dist
    const g = group.current
    g.position.set(sx + ((W / 2) * o - sx) * e, sy + (0.07 * dist - sy) * e, -dist)
    g.position.y += Math.sin(st.time * 1.6) * 0.025 * e * (1 - o)
    g.scale.setScalar(0.15 + 0.85 * e)
    g.rotation.set(-0.06 * o, (Math.PI / 2) * (1 - e) + 0.38 * e * (1 - o) + (intro ? Math.sin(st.hold * 2.4) * 0.22 * e : 0), 0)
    pivot.current.rotation.y = -(Math.PI - 0.1) * o
    dim.current.material.opacity = 0.62 * e
  })

  return (
    <Hud renderPriority={1}>
      <PerspectiveCamera ref={cam} makeDefault position={[0, 0, 0]} near={0.1} far={60} />
      <hemisphereLight args={['#fffaf0', '#8a7a66', 1.4]} />
      <directionalLight color="#fff1dc" intensity={1.7} position={[-2, 3, 5]} />
      <mesh
        ref={dim}
        position={[0, 0, -30]}
        onClick={(e) => {
          e.stopPropagation()
          if (!intro) onOutside()
        }}
      >
        <planeGeometry args={[400, 400]} />
        <meshBasicMaterial color="#14110d" transparent opacity={0} depthWrite={false} />
      </mesh>
      <group
        ref={group}
        onClick={(e) => {
          e.stopPropagation()
          if (!intro) onToggle()
        }}
        onPointerOver={() => {
          document.body.style.cursor = 'pointer'
        }}
        onPointerOut={() => {
          document.body.style.cursor = ''
        }}
      >
        {/* 뒤표지, 속지 덩어리(맨 위 쪽이 오른쪽 쪽), 책등 */}
        <mesh position={[0, 0, -T / 2 + CT / 2]} material={mats.coverM}>
          <boxGeometry args={[W, H, CT]} />
        </mesh>
        <mesh
          position={[0.02, 0, 0]}
          material={[mats.edgeM, mats.edgeM, mats.edgeM, mats.edgeM, mats.rightM, mats.edgeM]}
        >
          <boxGeometry args={[W - 0.05, H - 0.06, T - CT * 2]} />
        </mesh>
        <mesh position={[-W / 2 + CT / 2, 0, 0]} material={mats.coverM}>
          <boxGeometry args={[CT, H, T]} />
        </mesh>
        {/* 앞표지: 책등 쪽을 축으로 열린다. 안쪽 면이 왼쪽 쪽 */}
        <group ref={pivot} position={[-W / 2, 0, T / 2 - CT / 2]}>
          <mesh
            position={[W / 2, 0, 0]}
            material={[mats.coverM, mats.coverM, mats.coverM, mats.coverM, mats.frontM, mats.leftM]}
          >
            <boxGeometry args={[W, H, CT]} />
          </mesh>
        </group>
      </group>
    </Hud>
  )
}
