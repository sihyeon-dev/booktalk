import { useFrame } from '@react-three/fiber'
import { useEffect, useMemo, useRef, useState } from 'react'
import * as THREE from 'three'
import { coverTexture, spineTexture } from './textures'
import { useCoverImage } from './useCoverImage'

const PAGE_COLOR = '#efe6d2'
const RIBBON_COLOR = '#e8622c'

/**
 * 책 한 권. 상자 하나에 면마다 재질(앞뒤 표지, 책등, 종이)을 붙인다. 자리(place)가 바뀌면 부드럽게 옮겨 가고,
 * 마우스를 올리면 살짝 앞으로 나온다. 읽는 중인 책에는 주황 책갈피가 꽂힌다.
 * 크게 보는 중(hidden)이면 자리에서 감춘다. landing이 오르면 한 번 튀어 오른다(새로 꽂힌 책).
 */
function Book({ item, place, hidden, landing, fontsKey, onSelect, registerRef }) {
  const ref = useRef(null)
  const [hover, setHover] = useState(false)
  const hoverT = useRef(0)
  const landT = useRef(0)
  const first = useRef(true)
  const img = useCoverImage(item)
  const { t, h, dp } = place.size
  const { title } = item.book
  const { spineColor } = item
  // 제목·책등 색·표지 이미지가 바뀔 때만 다시 그린다. fontsKey: 글꼴을 불러온 뒤 한 번 더 그리기
  const spine = useMemo(() => spineTexture({ book: { title }, spineColor }, fontsKey), [title, spineColor, fontsKey])
  const cover = useMemo(() => coverTexture({ book: { title }, spineColor }, img, 'small'), [title, spineColor, img])
  useEffect(() => () => spine.dispose(), [spine])
  useEffect(() => () => cover.dispose(), [cover])

  useEffect(() => {
    registerRef(item.shelfBookId, ref.current)
    return () => registerRef(item.shelfBookId, null)
  }, [item.shelfBookId, registerRef])

  useEffect(() => {
    if (landing) landT.current = 1
  }, [landing])

  useFrame((_, dt) => {
    const m = ref.current
    if (!m) return
    const target = new THREE.Vector3(place.x, place.y, place.z)
    if (first.current) {
      m.position.set(place.x, place.y + 1.2, place.z)
      first.current = false
    }
    const k = 1 - Math.pow(0.0005, dt)
    hoverT.current += ((hover ? 1 : 0) - hoverT.current) * k
    target.z += hoverT.current * 0.07
    if (landT.current > 0) {
      landT.current = Math.max(0, landT.current - dt * 1.8)
      target.y += Math.sin(landT.current * Math.PI) * 0.16
    }
    m.position.lerp(target, k)
  })

  // 상자 면 순서: +x, -x, +y, -y, +z, -z. 세운 책은 책등(+z)이 앞, 표지는 옆면(±x)
  const materials = useMemo(() => {
    const paper = new THREE.MeshStandardMaterial({ color: PAGE_COLOR, roughness: 0.95 })
    const c = new THREE.MeshStandardMaterial({ map: cover, roughness: 0.65 })
    const s = new THREE.MeshStandardMaterial({ map: spine, roughness: 0.7 })
    return [c, c, paper, paper, s, paper]
  }, [cover, spine])
  useEffect(() => () => materials.forEach((m) => m.dispose()), [materials])

  return (
    <group
      ref={ref}
      rotation={[0, place.rotY, place.flat ? Math.PI / 2 : 0]}
      visible={!hidden}
      onClick={(e) => {
        e.stopPropagation()
        onSelect(item.shelfBookId)
      }}
      onPointerOver={(e) => {
        e.stopPropagation()
        setHover(true)
        document.body.style.cursor = 'pointer'
      }}
      onPointerOut={() => {
        setHover(false)
        document.body.style.cursor = ''
      }}
    >
      <mesh castShadow receiveShadow material={materials}>
        <boxGeometry args={[t, h, dp]} />
      </mesh>
      {item.readStatus === 'READING' && (
        <mesh castShadow position={[0, h / 2 + 0.035, -dp * 0.15]}>
          <boxGeometry args={[0.012, 0.09, 0.02]} />
          <meshStandardMaterial color={RIBBON_COLOR} roughness={0.6} />
        </mesh>
      )}
    </group>
  )
}

/** 책장의 책 전부. places는 roomSpec.layoutBooks 결과 */
export function Books({ books, places, focusedId, landingId, fontsKey, onSelect, registerRef }) {
  return books.map((item) => {
    const place = places.get(item.shelfBookId)
    if (!place) return null
    return (
      <Book
        key={item.shelfBookId}
        item={item}
        place={place}
        hidden={focusedId === item.shelfBookId}
        landing={landingId === item.shelfBookId}
        fontsKey={fontsKey}
        onSelect={onSelect}
        registerRef={registerRef}
      />
    )
  })
}
