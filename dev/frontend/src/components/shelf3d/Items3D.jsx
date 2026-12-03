import * as THREE from 'three'
import { useModel } from './models'

function M({ color, roughness = 0.7, metalness = 0, ...rest }) {
  return <meshStandardMaterial color={color} roughness={roughness} metalness={metalness} {...rest} />
}

// 꾸미기 아이템 5개(prd 4.4)는 모두 Blender로 직접 만든 소품 모델(models.js, public/shelf3d/models/*.glb)로 그린다
// (2026-12-03 사용자 결정: 코드 도형으로 그리던 13개는 없앰). 바닥(액자는 벽면) 가운데가 원점이고,
// 모델을 불러오기 전이나 실패했을 때만 비슷한 크기의 기본 도형을 그린다.

/** 모델이 있으면 모델, 없으면 기본 도형 */
function Model({ name, scale = 1, children }) {
  const model = useModel(name)
  if (model) return <primitive object={model} scale={scale} />
  return children
}

function Frame() {
  // 액자 모델(0.9 × 0.66, 뒷면이 원점, 직접 그린 풍경화)을 엽서 액자 크기로 줄인다
  return (
    <Model name="frame" scale={0.69}>
      <mesh castShadow position={[0, 0, 0.02]}>
        <boxGeometry args={[0.62, 0.46, 0.04]} />
        <M color="#6b4429" />
      </mesh>
    </Model>
  )
}

function FloorLamp({ night }) {
  return (
    <group>
      <Model name="floorLamp">
        <mesh castShadow position={[0, 0.8, 0]}>
          <cylinderGeometry args={[0.02, 0.02, 1.6, 10]} />
          <M color="#8a6a3a" metalness={0.6} roughness={0.4} />
        </mesh>
        <mesh castShadow position={[0, 1.55, 0]}>
          <cylinderGeometry args={[0.18, 0.3, 0.3, 20, 1, true]} />
          <M color="#efe3c8" side={THREE.DoubleSide} />
        </mesh>
      </Model>
      {/* 스탠드를 놓으면 서재가 밤 조명이 된다(decorView.isNightLight). 갓 아래에서 방을 밝힌다 */}
      {night && <pointLight color="#ffcf8a" intensity={2.4} distance={4.5} decay={1.5} position={[0, 1.45, 0]} />}
    </group>
  )
}

function Vase() {
  return (
    <Model name="vase">
      <mesh castShadow position={[0, 0.28, 0]}>
        <cylinderGeometry args={[0.12, 0.2, 0.56, 20]} />
        <M color="#4f7a8a" roughness={0.3} />
      </mesh>
    </Model>
  )
}

function SideTable() {
  return (
    <Model name="sideTable">
      <mesh castShadow receiveShadow position={[0, 0.58, 0]}>
        <cylinderGeometry args={[0.3, 0.3, 0.04, 24]} />
        <M color="#8a5a35" />
      </mesh>
      <mesh castShadow position={[0, 0.28, 0]}>
        <cylinderGeometry args={[0.04, 0.06, 0.56, 12]} />
        <M color="#5a3820" />
      </mesh>
    </Model>
  )
}

function Armchair() {
  const fabric = '#7a2e3a'
  return (
    <Model name="armchair">
      <group>
        <mesh castShadow receiveShadow position={[0, 0.25, 0]}>
          <boxGeometry args={[0.8, 0.22, 0.75]} />
          <M color={fabric} roughness={0.9} />
        </mesh>
        <mesh castShadow position={[0, 0.6, -0.3]}>
          <boxGeometry args={[0.8, 0.6, 0.16]} />
          <M color={fabric} roughness={0.9} />
        </mesh>
      </group>
    </Model>
  )
}

function Fallback() {
  return (
    <mesh castShadow position={[0, 0.06, 0]}>
      <boxGeometry args={[0.12, 0.12, 0.12]} />
      <M color="#c9a24a" />
    </mesh>
  )
}

export function ItemShape({ code, night }) {
  switch (code) {
    case 'POSTCARD_FRAME':
      return <Frame />
    case 'FLOOR_LAMP':
      return <FloorLamp night={night} />
    case 'VASE':
      return <Vase />
    case 'SIDE_TABLE':
      return <SideTable />
    case 'ARMCHAIR':
      return <Armchair />
    default:
      return <Fallback />
  }
}

/**
 * 방에 놓인 아이템(shelf-3d.md 6.2). items는 placement.settlePlacements로 지금 단계에 맞춘 것이다.
 * 바닥·가구 위 물건은 rotation(도)만큼 위에서 보아 시계 방향으로 돌린다.
 * 주인 화면이면 누를 수 있다(onPick: 그 아이템 고르기 → 옮기기·보관함으로). hiddenId는 지금 옮기는 중이라 숨기는 물건.
 */
export function PlacedItems({ items, night, onPick, hiddenId = null }) {
  return items.map((item) => {
    const p = item.placement
    if (!p || item.itemId === hiddenId) return null
    return (
      <group
        key={item.itemId}
        position={[p.x, p.y, p.z]}
        rotation={[0, (-(p.rotation ?? 0) * Math.PI) / 180, 0]}
        onClick={
          onPick
            ? (e) => {
                e.stopPropagation()
                onPick(item.itemId)
              }
            : undefined
        }
        onPointerOver={onPick ? () => (document.body.style.cursor = 'pointer') : undefined}
        onPointerOut={onPick ? () => (document.body.style.cursor = '') : undefined}
      >
        <ItemShape code={item.code} night={night} />
      </group>
    )
  })
}
