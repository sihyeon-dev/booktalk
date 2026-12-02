import { useThree } from '@react-three/fiber'
import { useEffect, useMemo, useRef } from 'react'
import * as THREE from 'three'
import { ItemShape } from './Items3D'
import { halfSize, surfaceAreas } from './placement'

const RAY = new THREE.Raycaster()
/** 미리보기 상자 높이(미터). 높은 가구 위는 눈높이보다 위라 바닥 판이 안 보여서, 물건을 감싸는 옅은 상자로도 알린다 */
const HEIGHT = {
  MUG: 0.11, WINDOW_PLANT: 0.32, DESK_LAMP: 0.45, BOOKEND: 0.23, RUG: 0.04, CAT_FIGURE: 0.27, ARMCHAIR: 1.0, GLOBE: 0.32,
  LIBRARY_LADDER: 2.2, CHANDELIER: 0.62, READING_TABLE: 0.82, STAINED_WINDOW: 0.62,
}
const NDC = new THREE.Vector2()
const HIT = new THREE.Vector3()

/** 화면 위치(clientX·Y)에서 나간 광선이 그 면의 영역들과 만나는 곳. 영역 밖이면 가장 가까운 영역의 가장자리 쪽 값 */
function pickPoint(event, el, camera, areas) {
  const rect = el.getBoundingClientRect()
  NDC.set(((event.clientX - rect.left) / rect.width) * 2 - 1, -((event.clientY - rect.top) / rect.height) * 2 + 1)
  RAY.setFromCamera(NDC, camera)
  let best = null
  for (const area of areas) {
    const plane = area.plane === 'wall' ? new THREE.Plane(new THREE.Vector3(0, 0, 1), -area.z) : new THREE.Plane(new THREE.Vector3(0, 1, 0), -area.y)
    if (!RAY.ray.intersectPlane(plane, HIT)) continue
    const dist = RAY.ray.origin.distanceTo(HIT)
    const [u, v] = area.plane === 'h' ? [HIT.x, HIT.z] : area.plane === 'wall' ? [HIT.x, HIT.y] : [HIT.z, 0]
    const outU = Math.max(0, area.u[0] - u, u - area.u[1])
    const outV = area.plane === 'sill' ? 0 : Math.max(0, area.v[0] - v, v - area.v[1])
    // 영역 안(조금 넉넉히)이면 가까운 것, 아니면 영역에서 덜 벗어난 것
    const score = outU + outV < 0.3 ? dist * 0.001 : 10 + outU + outV
    if (!best || score < best.score) best = { score, area: area.key, point: { x: HIT.x, y: HIT.y, z: HIT.z } }
  }
  return best
}

/**
 * 아이템 놓기 모드(shelf-3d.md 6.2). 마우스를 움직이면 놓을 곳 미리보기가 따라오고, 누르면 그 자리에 놓는다.
 * 터치는 누른 곳으로 미리보기만 옮기고 "여기에 놓기" 버튼으로 놓는다(손가락에 가려 보이지 않으므로).
 * 위치 계산(격자·겹침)은 부모가 placement.fitPlacement로 하고, 여기서는 광선이 닿은 곳을 알리고 미리보기를 그린다.
 *
 * @param placing { itemId, code, surface, fit: { x, y, z, rotation, valid } | null, onPoint(point, { area, commit }) }
 */
export function PlacementLayer({ placing, spec, night, shelfName }) {
  const camera = useThree((s) => s.camera)
  const gl = useThree((s) => s.gl)
  const areas = useMemo(() => surfaceAreas(placing.surface, spec), [placing.surface, spec])
  const onPoint = useRef(placing.onPoint)
  useEffect(() => {
    onPoint.current = placing.onPoint
  })

  useEffect(() => {
    const el = gl.domElement
    let down = null
    const report = (e, commit) => {
      const hit = pickPoint(e, el, camera, areas)
      if (hit) onPoint.current(hit.point, { area: hit.area, commit })
    }
    const move = (e) => {
      if (e.pointerType === 'mouse' && e.buttons === 0) report(e, false)
    }
    const press = (e) => {
      down = { x: e.clientX, y: e.clientY }
    }
    const release = (e) => {
      if (!down || Math.hypot(e.clientX - down.x, e.clientY - down.y) > 8) return
      down = null
      report(e, e.pointerType === 'mouse')
    }
    el.addEventListener('pointermove', move)
    el.addEventListener('pointerdown', press)
    el.addEventListener('pointerup', release)
    return () => {
      el.removeEventListener('pointermove', move)
      el.removeEventListener('pointerdown', press)
      el.removeEventListener('pointerup', release)
    }
  }, [gl, camera, areas])

  const fit = placing.fit
  if (!fit) return null
  const [a, b] = halfSize(placing.code, fit.rotation)
  const color = fit.valid ? '#3fa66b' : '#d64545'
  const wall = placing.surface === 'WALL'
  const ceiling = placing.surface === 'CEILING'
  // 놓을 곳 표시판: 수평면은 물건 아래, 벽은 물건 뒤, 천장은 위에 붙인다
  const marker = wall
    ? { position: [fit.x, fit.y, fit.z + 0.004], rotation: [0, 0, 0], size: [a * 2 + 0.08, b * 2 + 0.08] }
    : placing.surface === 'WINDOW'
      ? { position: [fit.x, fit.y + 0.004, fit.z], rotation: [-Math.PI / 2, 0, 0], size: [0.2, a * 2 + 0.06] }
      : { position: [fit.x, fit.y + (ceiling ? -0.004 : 0.012), fit.z], rotation: [ceiling ? Math.PI / 2 : -Math.PI / 2, 0, 0], size: [a * 2 + 0.06, b * 2 + 0.06] }
  return (
    <group>
      <mesh position={marker.position} rotation={marker.rotation} renderOrder={5}>
        <planeGeometry args={marker.size} />
        <meshBasicMaterial color={color} transparent opacity={0.42} depthWrite={false} side={THREE.DoubleSide} />
      </mesh>
      {!wall && (
        <mesh
          position={[fit.x, fit.y + (ceiling ? -1 : 1) * ((HEIGHT[placing.code] ?? 0.2) / 2 + 0.01), fit.z]}
          renderOrder={5}
        >
          <boxGeometry
            args={
              placing.surface === 'WINDOW'
                ? [0.2, HEIGHT[placing.code] ?? 0.2, a * 2 + 0.06]
                : [a * 2 + 0.06, HEIGHT[placing.code] ?? 0.2, b * 2 + 0.06]
            }
          />
          <meshBasicMaterial color={color} transparent opacity={0.16} depthWrite={false} />
        </mesh>
      )}
      <group position={[fit.x, fit.y, fit.z]} rotation={[0, (-fit.rotation * Math.PI) / 180, 0]}>
        <ItemShape code={placing.code} night={night} shelfName={shelfName} />
      </group>
    </group>
  )
}
