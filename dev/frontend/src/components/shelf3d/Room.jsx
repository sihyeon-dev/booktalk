import { useEffect, useState } from 'react'
import { BACK_Z, HALF_X, ROOM } from './roomSpec'
import { cornerShadeTexture, plankTexture, plasterTexture, wainscotTexture } from './textures'

/** 바닥은 꾸미는 공간(깊이 5m)보다 카메라 쪽으로 길게 깔아 화면 아래에서 끊겨 보이지 않게 한다 */
const FLOOR_FRONT = 12
const FLOOR_LEN = FLOOR_FRONT - (BACK_Z - 0.2)
const SIDE_FRONT = 7
const SIDE_LEN = SIDE_FRONT - BACK_Z
const SIDE_Z = (BACK_Z + SIDE_FRONT) / 2
/** 벽은 화면 위쪽까지 이어지게 실제 높이보다 높게 그린다(벽 위로 배경 띠가 보이지 않게) */
const WALL_VIS = 6
const TRIM = '#f6f2ea'
/** 걸레받이: 판벽 아래 바닥과 만나는 띠 */
const BASE_H = 0.11
const BASE_COLOR = '#ece3d3'

function useDisposable(factory) {
  const [value] = useState(factory)
  useEffect(() => () => value.dispose(), [value])
  return value
}

/**
 * 방 한 칸(가로 8m × 깊이 5m, 벽 3.4m): 뒷벽, 양옆 벽, 아래 1m 판벽과 몰딩, 왼쪽 벽 창문, 오른쪽 벽 작은 선반.
 * 바닥·벽은 색과 캔버스 무늬로만 그린다(질감 이미지 파일 없음). night이면 독서등을 켠 밤 조명.
 */
export function Room({ night }) {
  const floor = useDisposable(() => plankTexture([2.3, FLOOR_LEN / 5]))
  const back = useDisposable(() => plasterTexture([(ROOM.width + 0.4) / 3, WALL_VIS / 3]))
  const side = useDisposable(() => plasterTexture([SIDE_LEN / 3, WALL_VIS / 3], '#e7e0d3'))
  const wainsBack = useDisposable(() => wainscotTexture([ROOM.width / 1.2, 1]))
  const wainsSide = useDisposable(() => wainscotTexture([SIDE_LEN / 1.2, 1]))
  const shade = useDisposable(cornerShadeTexture)

  return (
    <group>
      <hemisphereLight args={['#fff6e8', '#b9a98c', night ? 0.45 : 1.0]} />
      <directionalLight
        castShadow
        color={night ? '#9fb2e0' : '#ffe7c4'}
        intensity={night ? 0.5 : 2.0}
        position={[-5, 9, 6]}
        shadow-mapSize={[2048, 2048]}
        shadow-camera-left={-7}
        shadow-camera-right={7}
        shadow-camera-top={7}
        shadow-camera-bottom={-7}
        shadow-bias={-0.0004}
        shadow-normalBias={0.02}
      />
      <directionalLight color="#dfe8ff" intensity={night ? 0.15 : 0.45} position={[6, 5, 9]} />

      {/* 바닥 */}
      <mesh receiveShadow position={[0, -0.12, (BACK_Z - 0.2 + FLOOR_FRONT) / 2]}>
        <boxGeometry args={[ROOM.width + 0.4, 0.24, FLOOR_LEN]} />
        <meshStandardMaterial map={floor.map} bumpMap={floor.bumpMap} bumpScale={1.6} color="#d1b08a" roughness={0.62} />
      </mesh>
      {/* 뒷벽·옆벽 */}
      <mesh receiveShadow position={[0, WALL_VIS / 2, BACK_Z - 0.1]}>
        <boxGeometry args={[ROOM.width + 0.4, WALL_VIS, 0.2]} />
        <meshStandardMaterial map={back.map} bumpMap={back.bumpMap} bumpScale={0.9} roughness={0.92} />
      </mesh>
      {[-1, 1].map((s) => (
        <mesh key={s} receiveShadow position={[s * (HALF_X + 0.1), WALL_VIS / 2, SIDE_Z]}>
          <boxGeometry args={[0.2, WALL_VIS, SIDE_LEN]} />
          <meshStandardMaterial map={side.map} bumpMap={side.bumpMap} bumpScale={0.9} roughness={0.92} emissive="#ffffff" emissiveMap={side.map} emissiveIntensity={night ? 0.1 : 0.3} />
        </mesh>
      ))}
      {/* 판벽 */}
      <mesh receiveShadow position={[0, 0.5, BACK_Z + 0.025]}>
        <boxGeometry args={[ROOM.width, 1.0, 0.05]} />
        <meshStandardMaterial map={wainsBack.map} bumpMap={wainsBack.bumpMap} bumpScale={1.2} roughness={0.75} />
      </mesh>
      {[-1, 1].map((s) => (
        <mesh key={s} receiveShadow position={[s * (HALF_X - 0.025), 0.5, SIDE_Z]}>
          <boxGeometry args={[0.05, 1.0, SIDE_LEN]} />
          <meshStandardMaterial map={wainsSide.map} bumpMap={wainsSide.bumpMap} bumpScale={1.2} roughness={0.75} emissive="#ffffff" emissiveMap={wainsSide.map} emissiveIntensity={night ? 0.08 : 0.25} />
        </mesh>
      ))}
      {/* 몰딩 */}
      <mesh position={[0, 1.02, BACK_Z + 0.04]}>
        <boxGeometry args={[ROOM.width, 0.05, 0.08]} />
        <meshStandardMaterial color={TRIM} roughness={0.5} />
      </mesh>
      {[-1, 1].map((s) => (
        <mesh key={s} position={[s * (HALF_X - 0.04), 1.02, SIDE_Z]}>
          <boxGeometry args={[0.08, 0.05, SIDE_LEN]} />
          <meshStandardMaterial color={TRIM} roughness={0.5} />
        </mesh>
      ))}
      {/* 걸레받이 */}
      <mesh castShadow receiveShadow position={[0, BASE_H / 2, BACK_Z + 0.065]}>
        <boxGeometry args={[ROOM.width, BASE_H, 0.03]} />
        <meshStandardMaterial color={BASE_COLOR} roughness={0.55} />
      </mesh>
      {[-1, 1].map((s) => (
        <mesh key={s} castShadow receiveShadow position={[s * (HALF_X - 0.065), BASE_H / 2, SIDE_Z]}>
          <boxGeometry args={[0.03, BASE_H, SIDE_LEN]} />
          <meshStandardMaterial color={BASE_COLOR} roughness={0.55} />
        </mesh>
      ))}
      {/* 구석 그늘: 바닥이 벽에 닿는 곳, 뒷벽과 옆벽이 만나는 세로 모서리 */}
      <CornerShade map={shade} position={[0, 0.003, BACK_Z + 0.08 + 0.35]} rotation={[-Math.PI / 2, 0, 0]} size={[ROOM.width, 0.7]} />
      {[-1, 1].map((s) => (
        <CornerShade key={`f${s}`} map={shade} position={[s * (HALF_X - 0.08 - 0.35), 0.003, SIDE_Z]} rotation={[-Math.PI / 2, 0, -s * Math.PI / 2]} size={[SIDE_LEN, 0.7]} />
      ))}
      {[-1, 1].map((s) => (
        <CornerShade key={`v${s}`} map={shade} position={[s * (HALF_X - 0.25), WALL_VIS / 2, BACK_Z + 0.006]} rotation={[0, 0, -s * Math.PI / 2]} size={[WALL_VIS, 0.5]} />
      ))}
      <WindowOnLeft night={night} />
      <ShelfOnRight />
    </group>
  )
}

/** 가장자리(텍스처 위쪽)가 진한 그늘 띠. 회전으로 진한 쪽이 구석을 향하게 놓는다 */
function CornerShade({ map, position, rotation, size }) {
  return (
    <mesh position={position} rotation={rotation} renderOrder={1}>
      <planeGeometry args={size} />
      <meshBasicMaterial map={map} transparent depthWrite={false} polygonOffset polygonOffsetFactor={-2} />
    </mesh>
  )
}

function WindowOnLeft({ night }) {
  return (
    <group position={[-HALF_X + 0.03, 2.1, BACK_Z + 2.1]}>
      <mesh>
        <boxGeometry args={[0.08, 1.5, 2.2]} />
        <meshStandardMaterial color={TRIM} roughness={0.5} />
      </mesh>
      <mesh position={[0.045, 0, 0]} rotation={[0, Math.PI / 2, 0]}>
        <planeGeometry args={[2.0, 1.3]} />
        <meshStandardMaterial
          color={night ? '#1d2a44' : '#cfe3f2'}
          emissive={night ? '#26365a' : '#dcecf7'}
          emissiveIntensity={night ? 0.6 : 0.9}
          roughness={0.2}
        />
      </mesh>
      <mesh position={[0.05, 0, 0]}>
        <boxGeometry args={[0.1, 1.3, 0.05]} />
        <meshStandardMaterial color={TRIM} />
      </mesh>
      <mesh position={[0.05, 0, 0]}>
        <boxGeometry args={[0.1, 0.05, 2.0]} />
        <meshStandardMaterial color={TRIM} />
      </mesh>
      {/* 창턱: 창가 아이템이 여기 놓인다 */}
      <mesh position={[0.08, -0.78, 0]} castShadow receiveShadow>
        <boxGeometry args={[0.22, 0.06, 2.3]} />
        <meshStandardMaterial color={TRIM} />
      </mesh>
    </group>
  )
}

function ShelfOnRight() {
  return (
    <group position={[HALF_X - 0.14, 1.9, BACK_Z + 1.6]}>
      <mesh castShadow receiveShadow>
        <boxGeometry args={[0.24, 0.04, 1.2]} />
        <meshStandardMaterial color="#8a5a3b" roughness={0.55} />
      </mesh>
      <mesh castShadow position={[0, 0.09, -0.35]}>
        <cylinderGeometry args={[0.06, 0.05, 0.14, 14]} />
        <meshStandardMaterial color="#b5653d" />
      </mesh>
      <mesh castShadow position={[0, 0.2, -0.35]}>
        <icosahedronGeometry args={[0.1, 0]} />
        <meshStandardMaterial color="#4f8f5a" flatShading />
      </mesh>
      <mesh castShadow position={[0, 0.13, 0.1]}>
        <boxGeometry args={[0.16, 0.22, 0.06]} />
        <meshStandardMaterial color="#2e4a6b" />
      </mesh>
      <mesh castShadow position={[0, 0.12, 0.17]}>
        <boxGeometry args={[0.16, 0.2, 0.05]} />
        <meshStandardMaterial color="#c9a24a" />
      </mesh>
    </group>
  )
}
