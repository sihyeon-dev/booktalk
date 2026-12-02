// 아이템 자유 배치 계산 (shelf-3d.md 6.2). React·three 없이 숫자만 다룬다(2D 대체 화면도 같이 씀).
// 서버는 "놓은 면(surface) + 좌표(미터) + 회전(도)"만 저장하고 면 종류·방 범위·45도 단위만 검사한다.
// 면의 실제 모양(지금 단계 가구의 윗면 등), 격자 맞추기, 물건끼리·가구와 겹치는지는 여기서 계산한다.
// 좌표는 world 기준: 방 가운데 바닥이 원점, 뒷벽은 -z, 카메라는 +z.

import { BACK_Z, furnitureZ, HALF_X, ROOM } from './roomSpec'

/** 아이템 종류(item.slotType) → 놓을 수 있는 면 */
export const SURFACE_OF = {
  FLOOR: 'FLOOR',
  WALL: 'WALL',
  WINDOW: 'WINDOW',
  DESK: 'FURNITURE_TOP',
  SHELF_TOP: 'FURNITURE_TOP',
  CEILING: 'CEILING',
}

export const SURFACE_LABELS = {
  FLOOR: '바닥',
  WALL: '벽',
  WINDOW: '창턱',
  FURNITURE_TOP: '가구 위',
  CEILING: '천장',
}

/** 격자 간격(미터). 바닥·천장 25cm, 벽 10cm, 가구 위·창턱 5cm */
export const GRID = { FLOOR: 0.25, WALL: 0.1, WINDOW: 0.05, FURNITURE_TOP: 0.05, CEILING: 0.25 }

/** 바닥·가구 위 물건만 45도씩 돌린다 */
export function isRotatable(surface) {
  return surface === 'FLOOR' || surface === 'FURNITURE_TOP'
}

/**
 * 물건이 차지하는 크기의 절반(미터). 바닥·가구 위·천장은 [가로 x, 깊이 z], 벽은 [가로 x, 높이 y], 창턱은 [z 방향, -].
 * 그림(Items3D)의 크기에 맞춘 값이다.
 */
const HALF_SIZE = {
  MUG: [0.06, 0.05],
  WINDOW_PLANT: [0.08, 0.08],
  DESK_LAMP: [0.12, 0.1],
  POSTCARD_FRAME: [0.31, 0.23],
  BOOKEND: [0.15, 0.08],
  RUG: [1.0, 1.0],
  CAT_FIGURE: [0.08, 0.07],
  WALL_CLOCK: [0.25, 0.25],
  ARMCHAIR: [0.48, 0.45],
  GLOBE: [0.1, 0.1],
  LIBRARY_LADDER: [0.25, 0.3],
  CHANDELIER: [0.32, 0.32],
  READING_TABLE: [0.62, 0.37],
  STAINED_WINDOW: [0.22, 0.06],
  NAME_PLATE: [0.46, 0.12],
}
/** 납작해서 다른 물건과 겹쳐도 되는 것(러그) */
const FLAT = new Set(['RUG'])

/** 회전을 반영한 반크기 [a, b]. 90·270도면 가로·세로가 바뀌고, 45도 단위면 대각선 상자로 넉넉히 잡는다 */
export function halfSize(code, rotation = 0) {
  const [a, b] = HALF_SIZE[code] ?? [0.08, 0.08]
  const r = ((rotation % 180) + 180) % 180
  if (r === 90) return [b, a]
  if (r === 45 || r === 135) {
    const d = (a + b) / Math.SQRT2
    return [d, d]
  }
  return [a, b]
}

/**
 * 지금 단계에서 그 면에 놓을 수 있는 영역들. 각 영역은 두 축(u, v)의 범위와 고정된 값 하나로 나타낸다.
 * - plane 'h'(수평면): u = x, v = z, 높이 y 고정
 * - plane 'wall'(뒷벽): u = x, v = y, z 고정
 * - plane 'sill'(왼쪽 창턱): u = z, x·y 고정
 * blocks: 그 영역 안에서 가구·책이 차지해 놓을 수 없는 곳 [u0, u1, v0, v1]
 */
export function surfaceAreas(surface, spec) {
  const fz = furnitureZ(spec)
  const top = spec.topY > 0
  switch (surface) {
    case 'FLOOR': {
      const blocks = [[-spec.w / 2 - 0.05, spec.w / 2 + 0.05, fz - spec.d / 2 - 0.1, fz + spec.d / 2 + 0.05]]
      if (spec.sideTable != null) blocks.push([spec.sideTable - 0.28, spec.sideTable + 0.28, fz + 0.12 - 0.28, fz + 0.12 + 0.28])
      return [{ key: 'floor', plane: 'h', y: 0, u: [-HALF_X + 0.2, HALF_X - 0.2], v: [BACK_Z + 0.12, 1.8], blocks }]
    }
    case 'WALL':
      return [
        {
          key: 'wall',
          plane: 'wall',
          z: BACK_Z + 0.02,
          u: [-HALF_X + 0.3, HALF_X - 0.3],
          v: [1.2, ROOM.height - 0.08],
          // 가구 앞에 가려지는 벽(가구 높이까지)
          blocks: [[-spec.w / 2 - 0.05, spec.w / 2 + 0.05, 0, spec.height + 0.08]],
        },
      ]
    case 'WINDOW':
      return [{ key: 'sill', plane: 'sill', x: -HALF_X + 0.14, y: 1.35, u: [BACK_Z + 0.97, BACK_Z + 3.23], blocks: [] }]
    case 'CEILING':
      return [{ key: 'ceiling', plane: 'h', y: ROOM.height, u: [-HALF_X + 0.5, HALF_X - 0.5], v: [BACK_Z + 0.5, 0.9], blocks: [] }]
    case 'FURNITURE_TOP': {
      if (top) {
        // 책상 윗면. 눕혀 쌓은 책 더미·세워 꽂은 줄·스탠드 자리는 비운다
        const blocks = spec.stacks.map((s) => [s.x - 0.2, s.x + 0.2, fz + s.z - 0.18, fz + s.z + 0.18])
        spec.rows.forEach((r) => blocks.push([r.x0 - 0.02, r.x1 + 0.02, fz + r.z - 0.36, fz + r.z + 0.02]))
        if (spec.lamp) blocks.push([spec.lamp.x - 0.1, spec.lamp.x + 0.22, fz + spec.lamp.z - 0.1, fz + spec.lamp.z + 0.12])
        return [
          {
            key: 'desk',
            plane: 'h',
            y: spec.topY,
            u: [-spec.w / 2 + 0.04, spec.w / 2 - 0.04],
            v: [fz - spec.d / 2 + 0.04, fz + spec.d / 2 - 0.04],
            blocks,
          },
        ]
      }
      const shelfTop = {
        key: 'shelfTop',
        plane: 'h',
        y: spec.height + 0.06,
        u: [-spec.w / 2 + 0.02, spec.w / 2 - 0.02],
        v: [fz - spec.d / 2 + 0.02, fz + spec.d / 2 + 0.02],
        blocks: spec.lamp ? [[spec.lamp.x - 0.1, spec.lamp.x + 0.22, fz - 0.12, fz + 0.12]] : [],
      }
      const table = {
        key: 'sideTable',
        plane: 'h',
        y: 0.62,
        u: [spec.sideTable - 0.22, spec.sideTable + 0.22],
        v: [fz + 0.12 - 0.22, fz + 0.12 + 0.22],
        blocks: [],
      }
      return [table, shelfTop]
    }
    default:
      return []
  }
}

/** 좌표 → 그 영역의 (u, v) */
function toUV(area, p) {
  if (area.plane === 'h') return [p.x, p.z]
  if (area.plane === 'wall') return [p.x, p.y]
  return [p.z, 0]
}

/** 영역의 (u, v) → 좌표 */
function fromUV(area, u, v) {
  if (area.plane === 'h') return { x: u, y: area.y, z: v }
  if (area.plane === 'wall') return { x: u, y: v, z: area.z }
  return { x: area.x, y: area.y, z: u }
}

/** 물건 반크기를 영역 축(u, v)에 맞춘다 */
function halfUV(area, code, rotation) {
  const [a, b] = halfSize(code, rotation)
  if (area.plane === 'sill') return [a, 0]
  return [a, b]
}

const snap = (value, step) => Math.round(value / step) * step
const clamp = (value, lo, hi) => (lo > hi ? (lo + hi) / 2 : Math.min(hi, Math.max(lo, value)))
const round2 = (value) => Math.round(value * 100) / 100

/** 두 상자가 겹치는가 (경계에 닿는 것은 괜찮음) */
function overlaps(a, b) {
  return a[0] < b[1] - 1e-6 && b[0] < a[1] - 1e-6 && a[2] < b[3] - 1e-6 && b[2] < a[3] - 1e-6
}

/** 좌표가 어느 영역 위인지 (높이·고정값이 가장 가까운 영역) */
function areaOf(areas, p) {
  let best = null
  let bestDist = Infinity
  for (const area of areas) {
    const [u, v] = toUV(area, p)
    const fixed = area.plane === 'h' ? Math.abs(p.y - area.y) : area.plane === 'wall' ? Math.abs(p.z - area.z) : Math.abs(p.y - area.y) + Math.abs(p.x - area.x)
    const outU = Math.max(0, area.u[0] - u, u - area.u[1])
    const outV = area.plane === 'sill' ? 0 : Math.max(0, area.v[0] - v, v - area.v[1])
    const dist = fixed * 4 + outU + outV
    if (dist < bestDist) {
      bestDist = dist
      best = area
    }
  }
  return best
}

/**
 * 놓으려는 곳을 격자에 맞추고 영역 안으로 당긴 뒤, 가구·다른 물건과 겹치는지 본다.
 * @param draft { surface, code, x, y, z, rotation }
 * @param others 같은 방에 놓인 다른 물건 [{ code, placement }]
 * @returns { x, y, z, rotation, valid, reason } | null(그 면이 지금 단계에 없음)
 */
export function fitPlacement(draft, spec, others = []) {
  const areas = surfaceAreas(draft.surface, spec)
  if (areas.length === 0) return null
  const area = draft.area ? (areas.find((a) => a.key === draft.area) ?? areaOf(areas, draft)) : areaOf(areas, draft)
  const rotation = isRotatable(draft.surface) ? (((draft.rotation ?? 0) % 360) + 360) % 360 : 0
  const [hu, hv] = halfUV(area, draft.code, rotation)
  const step = GRID[draft.surface] ?? 0.05
  let [u, v] = toUV(area, draft)
  u = clamp(snap(u, step), area.u[0] + hu, area.u[1] - hu)
  if (area.plane !== 'sill') v = clamp(snap(v, step), area.v[0] + hv, area.v[1] - hv)
  const p = fromUV(area, round2(u), round2(v))
  const box = [u - hu, u + hu, v - hv, v + hv]
  let reason = null
  if (area.blocks.some((b) => overlaps(box, b))) reason = '가구나 책과 겹칩니다'
  else if (!FLAT.has(draft.code)) {
    const hit = others.find((o) => {
      if (!o.placement || o.placement.surface !== draft.surface || FLAT.has(o.code)) return false
      if (areaOf(areas, o.placement) !== area) return false
      const [ou, ov] = toUV(area, o.placement)
      const [ohu, ohv] = halfUV(area, o.code, o.placement.rotation)
      return overlaps(box, [ou - ohu, ou + ohu, ov - ohv, ov + ohv])
    })
    if (hit) reason = `${hit.name ?? '다른 물건'}과 겹칩니다`
  }
  return { ...p, rotation, area: area.key, valid: reason === null, reason }
}

/**
 * 그 면에서 비어 있는 곳을 찾는다. near가 있으면 그 가까운 곳부터, 없으면 영역 가운데부터 격자를 넓혀 가며 찾는다.
 * 보관함에서 처음 꺼낼 때의 자리, 단계가 바뀌어 겹치게 된 물건을 밀어낼 자리, 2D 대체 화면의 "빈 곳에 놓기"에 쓴다.
 */
export function findFreeSpot({ surface, code, rotation = 0 }, spec, others = [], near = null) {
  const areas = surfaceAreas(surface, spec)
  if (areas.length === 0) return null
  const step = GRID[surface] ?? 0.05
  const ordered = near ? [areaOf(areas, near), ...areas.filter((a) => a !== areaOf(areas, near))] : areas
  for (const area of ordered) {
    const [cu, cv] = near && area === ordered[0] ? toUV(area, near) : [(area.u[0] + area.u[1]) / 2, area.plane === 'sill' ? 0 : (area.v[0] + area.v[1]) / 2]
    const maxRing = Math.ceil(Math.max(area.u[1] - area.u[0], area.plane === 'sill' ? 0 : area.v[1] - area.v[0]) / step) + 1
    const vRange = (ring) => (area.plane === 'sill' ? 0 : ring)
    for (let ring = 0; ring <= maxRing; ring++) {
      for (let du = -ring; du <= ring; du++) {
        for (let dv = -vRange(ring); dv <= vRange(ring); dv++) {
          // 이번 고리(가장자리)만 본다
          if (Math.abs(du) !== ring && Math.abs(dv) !== ring) continue
          const p = fromUV(area, cu + du * step, cv + dv * step)
          const fit = fitPlacement({ surface, code, rotation, area: area.key, ...p }, spec, others)
          if (fit?.valid) return fit
        }
      }
    }
  }
  return null
}

/**
 * 서버에 저장된 배치를 지금 단계의 방에 맞춘다(그리기 직전에). 저장된 곳이 그대로 맞으면 그대로 두고,
 * 단계가 바뀌어 가구 위 면이 없어졌거나 가구·다른 물건과 겹치면 가까운 빈 곳으로 옮겨 보여 준다(shelf-3d.md 6.2).
 * @param items [{ itemId, code, name, slotType, placement }] (해금 순서)
 * @returns 같은 배열, placement가 맞춘 값으로 바뀜. 놓을 곳을 못 찾은 물건은 빠진다
 */
export function settlePlacements(items, spec) {
  const settled = []
  for (const item of items) {
    const p = item.placement
    if (!p) continue
    const draft = { surface: p.surface, code: item.code, x: p.x, y: p.y, z: p.z, rotation: p.rotation }
    let fit = fitPlacement(draft, spec, settled)
    if (fit && !fit.valid) fit = findFreeSpot(draft, spec, settled, draft)
    if (!fit) continue
    settled.push({ ...item, placement: { surface: p.surface, x: fit.x, y: fit.y, z: fit.z, rotation: fit.rotation } })
  }
  return settled
}
