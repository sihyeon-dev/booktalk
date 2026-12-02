import { RoundedBox, useGLTF } from '@react-three/drei'
import { Component, Suspense } from 'react'
import { FURNITURE_MODELS } from './models'

const WOOD = '#8a5a3b'
const WOOD_D = '#6b4429'
const SHELF_WOOD = '#7a4e33'
const SHELF_BACK = '#5a3925'
const METAL = '#3a3f47'
const BRASS = '#c9a24a'

function Box({ args, position, color, roughness = 0.6, metalness = 0, rotation }) {
  return (
    <mesh castShadow receiveShadow position={position} rotation={rotation}>
      <boxGeometry args={args} />
      <meshStandardMaterial color={color} roughness={roughness} metalness={metalness} />
    </mesh>
  )
}

/** 책상 스탠드. 독서등 아이템과는 별개로 가구에 딸린 작은 스탠드 */
export function DeskLamp({ position, lit = true }) {
  return (
    <group position={position}>
      <mesh castShadow position={[0, 0.012, 0]}>
        <cylinderGeometry args={[0.08, 0.09, 0.025, 20]} />
        <meshStandardMaterial color={METAL} roughness={0.4} metalness={0.6} />
      </mesh>
      <mesh castShadow position={[0.05, 0.21, 0.02]} rotation={[0, 0, -0.25]}>
        <cylinderGeometry args={[0.012, 0.012, 0.42, 8]} />
        <meshStandardMaterial color={METAL} roughness={0.4} metalness={0.6} />
      </mesh>
      <mesh castShadow position={[0.13, 0.4, 0.05]} rotation={[0, 0, 0.6]}>
        <coneGeometry args={[0.09, 0.13, 20, 1, true]} />
        <meshStandardMaterial color="#2f5d50" roughness={0.5} side={2} />
      </mesh>
      <mesh position={[0.15, 0.36, 0.05]}>
        <sphereGeometry args={[0.03, 12, 8]} />
        <meshStandardMaterial color="#fff3d6" emissive="#ffd58a" emissiveIntensity={lit ? 2 : 0.2} />
      </mesh>
      {lit && <pointLight color="#ffcf8a" intensity={1.6} distance={2.4} decay={1.5} position={[0.16, 0.33, 0.05]} />}
    </group>
  )
}

function DeskShape({ spec }) {
  const { w, d } = spec
  const big = spec.kind === 'deskWide'
  return (
    <group>
      <RoundedBox args={[w, 0.07, d]} radius={0.015} smoothness={2} position={[0, 0.765, 0]} castShadow receiveShadow>
        <meshStandardMaterial color={WOOD} roughness={0.55} />
      </RoundedBox>
      {[-1, 1].flatMap((sx) =>
        [-1, 1].map((sz) => (
          <Box key={`${sx}${sz}`} args={[0.07, 0.73, 0.07]} position={[sx * (w / 2 - 0.09), 0.365, sz * (d / 2 - 0.09)]} color={WOOD_D} />
        )),
      )}
      {big && (
        <>
          <Box args={[0.62, 0.34, d - 0.14]} position={[w / 2 - 0.42, 0.56, 0]} color={WOOD_D} />
          <Box args={[0.16, 0.025, 0.03]} position={[w / 2 - 0.42, 0.64, d / 2 - 0.06]} color={BRASS} roughness={0.3} metalness={0.7} />
          <Box args={[0.16, 0.025, 0.03]} position={[w / 2 - 0.42, 0.48, d / 2 - 0.06]} color={BRASS} roughness={0.3} metalness={0.7} />
        </>
      )}
    </group>
  )
}

function ShelfShape({ spec }) {
  const { w: W, height: H, d: D, bays, levels, thickness: T } = spec
  const bayW = (W - T * (bays + 1)) / bays
  const step = (H - 0.1) / levels
  return (
    <group>
      {Array.from({ length: bays + 1 }, (_, i) => (
        <Box key={`side${i}`} args={[T, H, D]} position={[-W / 2 + T / 2 + i * (bayW + T), H / 2, 0]} color={SHELF_WOOD} />
      ))}
      <RoundedBox args={[W + 0.08, 0.06, D + 0.06]} radius={0.01} smoothness={2} position={[0, H + 0.03, 0]} castShadow receiveShadow>
        <meshStandardMaterial color={SHELF_WOOD} roughness={0.6} />
      </RoundedBox>
      <Box args={[W, 0.1, D]} position={[0, 0.05, 0]} color={WOOD_D} />
      <Box args={[W, H, 0.02]} position={[0, H / 2, -D / 2 + 0.01]} color={SHELF_BACK} roughness={0.85} />
      {Array.from({ length: levels - 1 }, (_, k) => (
        <Box key={`level${k}`} args={[W - 0.02, 0.03, D - 0.03]} position={[0, 0.1 + (k + 1) * step, 0]} color={SHELF_WOOD} />
      ))}
    </group>
  )
}

/** 책장 단계에서 책상 위 아이템(머그잔·독서등·지구본)을 놓는 작은 협탁 */
function SideTable({ x }) {
  return (
    <group position={[x, 0, 0.12]}>
      <mesh castShadow receiveShadow position={[0, 0.6, 0]}>
        <cylinderGeometry args={[0.26, 0.26, 0.04, 28]} />
        <meshStandardMaterial color={WOOD} roughness={0.55} />
      </mesh>
      <mesh castShadow position={[0, 0.3, 0]}>
        <cylinderGeometry args={[0.035, 0.05, 0.58, 12]} />
        <meshStandardMaterial color={WOOD_D} />
      </mesh>
      <mesh castShadow receiveShadow position={[0, 0.015, 0]}>
        <cylinderGeometry args={[0.18, 0.2, 0.03, 24]} />
        <meshStandardMaterial color={WOOD_D} />
      </mesh>
    </group>
  )
}

/** 받아 둔 .glb 모델(models.js에 주소를 적었을 때만). 크기는 기본 도형과 같은 바닥 폭으로 맞춘다 */
function GltfFurniture({ url, spec }) {
  const { scene } = useGLTF(url)
  return <primitive object={scene.clone(true)} scale={1} userData={{ spec }} />
}

/** 모델을 못 불러오면 기본 도형으로 그린다 */
class ModelFallback extends Component {
  constructor(props) {
    super(props)
    this.state = { failed: false }
  }

  static getDerivedStateFromError() {
    return { failed: true }
  }

  render() {
    return this.state.failed ? this.props.fallback : this.props.children
  }
}

/**
 * 성장 단계 가구(책상 → 작은 책장 → 도서관, shelf-3d.md 6.1). spec은 roomSpec.furnitureSpec.
 * 모델 교체 지점: models.js의 FURNITURE_MODELS[spec.kind]에 .glb 주소가 있으면 그 모델을 쓰고, 없으면 코드 도형.
 */
export function Furniture({ spec, onClick, onPointerOver, onPointerOut }) {
  const shape = spec.topY > 0 ? <DeskShape spec={spec} /> : <ShelfShape spec={spec} />
  const url = FURNITURE_MODELS[spec.kind]
  return (
    <group>
      <group onClick={onClick} onPointerOver={onPointerOver} onPointerOut={onPointerOut}>
        {url ? (
          <ModelFallback fallback={shape}>
            <Suspense fallback={shape}>
              <GltfFurniture url={url} spec={spec} />
            </Suspense>
          </ModelFallback>
        ) : (
          shape
        )}
      </group>
      {spec.lamp && <DeskLamp position={[spec.lamp.x, spec.lamp.y, spec.lamp.z]} />}
      {spec.sideTable != null && <SideTable x={spec.sideTable} />}
    </group>
  )
}

export function Bookend({ position }) {
  return <Box args={[0.025, 0.26, 0.2]} position={position} color={METAL} roughness={0.4} metalness={0.6} />
}
