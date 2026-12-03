import { RoundedBox } from '@react-three/drei'
import { useModel } from './models'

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

/**
 * 성장 단계 가구(책상 → 작은 책장 → 도서관, shelf-3d.md 6.1). spec은 roomSpec.furnitureSpec.
 * 시안과 같은 가구 모델(models.js MODEL_FILES[spec.kind])을 쓰고, 불러오는 중이거나 못 불러오면 코드 도형.
 * 모델은 기본 도형과 같은 크기(폭·높이·깊이)로 만들어져 있어 책 놓는 자리 계산(roomSpec)이 그대로 맞는다.
 */
export function Furniture({ spec, onClick, onPointerOver, onPointerOut }) {
  const model = useModel(spec.kind)
  const shape = spec.topY > 0 ? <DeskShape spec={spec} /> : <ShelfShape spec={spec} />
  return (
    <group>
      <group onClick={onClick} onPointerOver={onPointerOver} onPointerOut={onPointerOut}>
        {model ? <primitive object={model} /> : shape}
      </group>
    </group>
  )
}

export function Bookend({ position }) {
  return <Box args={[0.025, 0.26, 0.2]} position={position} color={METAL} roughness={0.4} metalness={0.6} />
}
