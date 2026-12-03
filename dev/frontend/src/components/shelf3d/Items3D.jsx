import { useEffect, useMemo, useState } from 'react'
import * as THREE from 'three'
import { DeskLamp } from './Furniture'
import { useModel } from './models'
import { clockFaceTexture, globeTexture, nameplateTexture, paintingTexture, rugTexture, stainedGlassTexture } from './textures'

function useTex(make) {
  const [t] = useState(make)
  useEffect(() => () => t.dispose(), [t])
  return t
}

function M({ color, roughness = 0.7, metalness = 0, ...rest }) {
  return <meshStandardMaterial color={color} roughness={roughness} metalness={metalness} {...rest} />
}

// 아이템 15개(prd 4.4)를 코드로 만든 기본 도형으로 그린다. 바닥(또는 벽면) 가운데가 원점.
// 시안에 모델이 있는 안락의자·액자는 그 모델(models.js)을 쓰고, 불러오기 전·실패 시 기본 도형.

function Mug() {
  return (
    <group>
      <mesh castShadow position={[0, 0.05, 0]}>
        <cylinderGeometry args={[0.04, 0.035, 0.1, 18]} />
        <M color="#f3efe6" roughness={0.4} />
      </mesh>
      <mesh castShadow position={[0.045, 0.05, 0]} rotation={[Math.PI / 2, 0, 0]}>
        <torusGeometry args={[0.022, 0.007, 8, 16]} />
        <M color="#f3efe6" roughness={0.4} />
      </mesh>
      <mesh position={[0, 0.097, 0]} rotation={[-Math.PI / 2, 0, 0]}>
        <circleGeometry args={[0.034, 16]} />
        <M color="#5a3420" />
      </mesh>
    </group>
  )
}

function Plant() {
  return (
    <group>
      <mesh castShadow position={[0, 0.07, 0]}>
        <cylinderGeometry args={[0.07, 0.055, 0.14, 14]} />
        <M color="#b5653d" />
      </mesh>
      <mesh castShadow position={[0, 0.22, 0]}>
        <icosahedronGeometry args={[0.12, 0]} />
        <M color="#4f8f5a" flatShading />
      </mesh>
      <mesh castShadow position={[0.05, 0.3, 0.02]}>
        <icosahedronGeometry args={[0.07, 0]} />
        <M color="#5fa36a" flatShading />
      </mesh>
    </group>
  )
}

function Frame() {
  const map = useTex(paintingTexture)
  const model = useModel('frame')
  // 시안 액자 모델(0.9 × 0.66, 뒷면이 원점)을 엽서 액자 크기로 줄이고, 그림 면에 풍경화를 넣는다
  const framed = useMemo(() => {
    if (!model) return null
    model.traverse((o) => {
      if (!o.isMesh || o.material.name !== 'picture' || o.material.userData.painted) return
      const t = map.clone()
      t.flipY = false
      t.needsUpdate = true
      o.material = new THREE.MeshStandardMaterial({ map: t, roughness: 0.9 })
      o.material.userData.painted = true
    })
    return model
  }, [model, map])
  if (framed) return <primitive object={framed} scale={0.69} />
  return (
    <group position={[0, 0, 0.02]}>
      <mesh castShadow>
        <boxGeometry args={[0.62, 0.46, 0.04]} />
        <M color="#6b4429" />
      </mesh>
      <mesh position={[0, 0, 0.021]}>
        <planeGeometry args={[0.52, 0.36]} />
        <meshStandardMaterial map={map} roughness={0.8} />
      </mesh>
    </group>
  )
}

function ItemBookend() {
  return (
    <group>
      {[-0.12, 0.12].map((x) => (
        <group key={x} position={[x, 0, 0]}>
          <mesh castShadow position={[0, 0.11, 0]}>
            <boxGeometry args={[0.02, 0.22, 0.14]} />
            <M color="#3a3f47" metalness={0.6} roughness={0.4} />
          </mesh>
        </group>
      ))}
      {[-0.07, -0.02, 0.03, 0.08].map((x, i) => (
        <mesh key={x} castShadow position={[x, 0.1, 0]}>
          <boxGeometry args={[0.04, 0.2 - (i % 2) * 0.02, 0.13]} />
          <M color={['#7a2e3a', '#2e4a6b', '#c9a24a', '#2f5d50'][i]} />
        </mesh>
      ))}
    </group>
  )
}

function Rug() {
  const map = useTex(rugTexture)
  return (
    <mesh receiveShadow position={[0, 0.006, 0]} rotation={[-Math.PI / 2, 0, 0]}>
      <circleGeometry args={[1.0, 48]} />
      <meshStandardMaterial map={map} roughness={0.95} />
    </mesh>
  )
}

function Cat() {
  return (
    <group>
      <mesh castShadow position={[0, 0.08, 0]} scale={[1, 1.1, 0.8]}>
        <sphereGeometry args={[0.075, 16, 12]} />
        <M color="#3a3f47" />
      </mesh>
      <mesh castShadow position={[0, 0.19, 0.01]}>
        <sphereGeometry args={[0.05, 16, 12]} />
        <M color="#3a3f47" />
      </mesh>
      {[-0.025, 0.025].map((x) => (
        <mesh key={x} castShadow position={[x, 0.24, 0.01]}>
          <coneGeometry args={[0.016, 0.04, 4]} />
          <M color="#3a3f47" />
        </mesh>
      ))}
    </group>
  )
}

function Clock() {
  const map = useTex(clockFaceTexture)
  return (
    <group position={[0, 0, 0.03]}>
      <mesh castShadow rotation={[Math.PI / 2, 0, 0]}>
        <cylinderGeometry args={[0.24, 0.24, 0.05, 32]} />
        <M color="#6b4429" />
      </mesh>
      <mesh position={[0, 0, 0.026]}>
        <circleGeometry args={[0.21, 32]} />
        <meshStandardMaterial map={map} roughness={0.6} />
      </mesh>
    </group>
  )
}

function Armchair() {
  const fabric = '#7a2e3a'
  const model = useModel('armchair')
  if (model) return <primitive object={model} />
  return (
    <group>
      <mesh castShadow receiveShadow position={[0, 0.25, 0]}>
        <boxGeometry args={[0.8, 0.22, 0.75]} />
        <M color={fabric} roughness={0.9} />
      </mesh>
      <mesh castShadow position={[0, 0.6, -0.3]}>
        <boxGeometry args={[0.8, 0.6, 0.16]} />
        <M color={fabric} roughness={0.9} />
      </mesh>
      {[-0.36, 0.36].map((x) => (
        <mesh key={x} castShadow position={[x, 0.42, 0.02]}>
          <boxGeometry args={[0.1, 0.25, 0.7]} />
          <M color={fabric} roughness={0.9} />
        </mesh>
      ))}
      {[-0.32, 0.32].flatMap((x) =>
        [-0.28, 0.28].map((z) => (
          <mesh key={`${x}${z}`} castShadow position={[x, 0.07, z]}>
            <cylinderGeometry args={[0.025, 0.02, 0.14, 8]} />
            <M color="#3d2617" />
          </mesh>
        )),
      )}
    </group>
  )
}

function Globe() {
  const map = useTex(globeTexture)
  return (
    <group>
      <mesh castShadow position={[0, 0.015, 0]}>
        <cylinderGeometry args={[0.06, 0.07, 0.03, 16]} />
        <M color="#6b4429" />
      </mesh>
      <mesh castShadow position={[0, 0.07, 0]}>
        <cylinderGeometry args={[0.008, 0.008, 0.1, 8]} />
        <M color="#c9a24a" metalness={0.7} roughness={0.3} />
      </mesh>
      <mesh castShadow position={[0, 0.2, 0]} rotation={[0, 0, 0.4]}>
        <sphereGeometry args={[0.1, 24, 16]} />
        <meshStandardMaterial map={map} roughness={0.5} />
      </mesh>
    </group>
  )
}

function Ladder() {
  return (
    <group rotation={[-0.25, 0, 0]}>
      {[-0.2, 0.2].map((x) => (
        <mesh key={x} castShadow position={[x, 1.1, 0]}>
          <boxGeometry args={[0.05, 2.2, 0.05]} />
          <M color="#8a5a3b" />
        </mesh>
      ))}
      {Array.from({ length: 7 }, (_, i) => (
        <mesh key={i} castShadow position={[0, 0.25 + i * 0.3, 0]}>
          <boxGeometry args={[0.4, 0.035, 0.04]} />
          <M color="#8a5a3b" />
        </mesh>
      ))}
    </group>
  )
}

function Chandelier({ night }) {
  return (
    <group>
      <mesh position={[0, -0.25, 0]}>
        <cylinderGeometry args={[0.008, 0.008, 0.5, 6]} />
        <M color="#c9a24a" metalness={0.7} roughness={0.3} />
      </mesh>
      <mesh castShadow position={[0, -0.55, 0]}>
        <torusGeometry args={[0.28, 0.02, 8, 32]} />
        <M color="#c9a24a" metalness={0.7} roughness={0.3} />
      </mesh>
      {Array.from({ length: 6 }, (_, i) => {
        const a = (i / 6) * Math.PI * 2
        return (
          <mesh key={i} position={[Math.cos(a) * 0.28, -0.48, Math.sin(a) * 0.28]}>
            <sphereGeometry args={[0.035, 10, 8]} />
            <meshStandardMaterial color="#fff3d6" emissive="#ffd58a" emissiveIntensity={night ? 2.5 : 1} />
          </mesh>
        )
      })}
      {night && <pointLight color="#ffcf8a" intensity={2} distance={5} decay={1.5} position={[0, -0.6, 0]} />}
    </group>
  )
}

function ReadingTable() {
  return (
    <group>
      <mesh castShadow receiveShadow position={[0, 0.74, 0]}>
        <boxGeometry args={[1.2, 0.05, 0.7]} />
        <M color="#6b4429" roughness={0.55} />
      </mesh>
      {[-0.52, 0.52].flatMap((x) =>
        [-0.28, 0.28].map((z) => (
          <mesh key={`${x}${z}`} castShadow position={[x, 0.36, z]}>
            <boxGeometry args={[0.06, 0.72, 0.06]} />
            <M color="#4d3020" />
          </mesh>
        )),
      )}
      <mesh castShadow position={[0.3, 0.79, 0]} rotation={[0, 0.3, 0]}>
        <boxGeometry args={[0.32, 0.04, 0.24]} />
        <M color="#2e4a6b" />
      </mesh>
    </group>
  )
}

function StainedWindow() {
  const map = useTex(stainedGlassTexture)
  // 창턱 위에 세우는 작은 스테인드글라스 판
  return (
    <group rotation={[0, Math.PI / 2, 0]}>
      <mesh castShadow position={[0, 0.3, 0]}>
        <boxGeometry args={[0.42, 0.6, 0.03]} />
        <M color="#3a2a1a" />
      </mesh>
      <mesh position={[0, 0.3, 0.016]}>
        <planeGeometry args={[0.36, 0.54]} />
        <meshStandardMaterial map={map} emissive="#ffffff" emissiveMap={map} emissiveIntensity={0.5} roughness={0.3} />
      </mesh>
    </group>
  )
}

function NamePlate({ name }) {
  const map = useMemo(() => nameplateTexture(name), [name])
  useEffect(() => () => map.dispose(), [map])
  return (
    <mesh castShadow position={[0, 0, 0.02]}>
      <boxGeometry args={[0.9, 0.22, 0.03]} />
      <meshStandardMaterial attach="material-4" map={map} roughness={0.4} metalness={0.4} />
      <meshStandardMaterial attach="material-0" color="#7a5a1a" />
      <meshStandardMaterial attach="material-1" color="#7a5a1a" />
      <meshStandardMaterial attach="material-2" color="#7a5a1a" />
      <meshStandardMaterial attach="material-3" color="#7a5a1a" />
      <meshStandardMaterial attach="material-5" color="#7a5a1a" />
    </mesh>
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

export function ItemShape({ code, night, shelfName }) {
  switch (code) {
    case 'MUG':
      return <Mug />
    case 'WINDOW_PLANT':
      return <Plant />
    case 'DESK_LAMP':
      return <DeskLamp position={[0, 0, 0]} lit={night} />
    case 'POSTCARD_FRAME':
      return <Frame />
    case 'BOOKEND':
      return <ItemBookend />
    case 'RUG':
      return <Rug />
    case 'CAT_FIGURE':
      return <Cat />
    case 'WALL_CLOCK':
      return <Clock />
    case 'ARMCHAIR':
      return <Armchair />
    case 'GLOBE':
      return <Globe />
    case 'LIBRARY_LADDER':
      return <Ladder />
    case 'CHANDELIER':
      return <Chandelier night={night} />
    case 'READING_TABLE':
      return <ReadingTable />
    case 'STAINED_WINDOW':
      return <StainedWindow />
    case 'NAME_PLATE':
      return <NamePlate name={shelfName} />
    default:
      return <Fallback />
  }
}

/**
 * 방에 놓인 아이템(shelf-3d.md 6.2). items는 placement.settlePlacements로 지금 단계에 맞춘 것이다.
 * 바닥·가구 위 물건은 rotation(도)만큼 위에서 보아 시계 방향으로 돌린다.
 * 주인 화면이면 누를 수 있다(onPick: 그 아이템 고르기 → 옮기기·보관함으로). hiddenId는 지금 옮기는 중이라 숨기는 물건.
 */
export function PlacedItems({ items, night, shelfName, onPick, hiddenId = null }) {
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
        <ItemShape code={item.code} night={night} shelfName={shelfName} />
      </group>
    )
  })
}
