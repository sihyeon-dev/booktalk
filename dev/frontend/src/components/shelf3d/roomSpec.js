// 3D 내 서재의 크기·가구·책 자리·카메라 계산 (shelf-3d.md 2·6장). React·three 없이 숫자만 다룬다.
// 단위는 미터. 방 가운데 바닥이 원점이고, 뒷벽은 -z 쪽, 카메라는 +z 쪽에서 뒷벽을 본다.

import { spineColor } from '../bookFormat'
import { spineSize } from '../shelf/shelfFormat'

export const ROOM = { width: 8, depth: 5, height: 3.4 }
export const BACK_Z = -ROOM.depth / 2
export const HALF_X = ROOM.width / 2
/** 판벽(1m)·몰딩이 벽에서 0.08m 나와 있어, 가구를 벽에서 0.1m 띄운다 */
export const WALL_GAP = 0.1

/** design-system.md 책등 색 8가지(tokens.css --spine-1~8). 서버 spineColor가 없을 때만 쓴다 */
const SPINE_TOKENS = ['#2e4a6b', '#7a2e3a', '#2f5d50', '#c9a24a', '#d9cbb0', '#4b3f6b', '#a4512f', '#8fa7a0']

function hash(text) {
  let h = 2166136261
  for (const ch of String(text)) {
    h ^= ch.codePointAt(0)
    h = Math.imul(h, 16777619)
  }
  return h >>> 0
}

/** 서재 책의 책등 색(#rrggbb). 서버가 정한 spine_color를 먼저 쓴다. */
export function bookColor(item) {
  if (item.spineColor && /^#[0-9a-f]{6}$/i.test(item.spineColor)) return item.spineColor
  return SPINE_TOKENS[spineColor(item.book.isbn13, item.book.title) - 1]
}

/** 밝은 책등이면 글자를 어둡게 쓴다 */
export function isLightColor(hex) {
  const n = parseInt(hex.slice(1), 16)
  const lum = (0.299 * (n >> 16) + 0.587 * ((n >> 8) & 255) + 0.114 * (n & 255)) / 255
  return lum > 0.6
}

/**
 * 책 한 권의 크기. 두께는 2D 책장의 책등 너비(30·36·44px)를 그대로 따르고, 높이·깊이는 ISBN으로 정해
 * 같은 책은 늘 같은 모양이 된다. t 두께, h 높이, dp 깊이, jitter 쌓을 때 흐트러짐(0~1).
 */
export function bookSize(item) {
  const key = item.book.isbn13 ?? `book-${item.shelfBookId}`
  const r = hash(key)
  const px = /^\d{13}$/.test(String(item.book.isbn13)) ? spineSize(item.book.isbn13).width : [30, 36, 44][r % 3]
  return {
    t: px / 400,
    h: 0.44 + ((r >>> 4) % 1000) / 1000 * 0.12,
    dp: 0.29 + ((r >>> 12) % 1000) / 1000 * 0.06,
    jitter: ((r >>> 20) % 1000) / 1000,
  }
}

/**
 * 성장 단계별 가구(shelf-3d.md 6.1). 단계는 서버(decor.stage)가 읽은 권수로 정하고 내려가지 않는다.
 * 책상 단계 안에서는 담은 책이 7권 이상이면 넓은 책상으로 바꾼다(같은 단계 안의 모양 변화, 제안).
 * 반환: kind, w·d(바닥에서 차지하는 크기), height(가구 높이), topY(책상 윗면, 책장은 0), stacks(눕혀 쌓는 자리),
 * rows(세워 꽂는 단: y 단 윗면, x0~x1, z 앞쪽 끝), lamp(스탠드 자리), sideTable(책장 단계의 협탁 x)
 */
export function furnitureSpec(stage, bookCount) {
  if (stage === 'SMALL_SHELF' || stage === 'LIBRARY') {
    const big = stage === 'LIBRARY'
    const bays = big ? 2 : 1
    const levels = big ? 4 : 3
    const W = big ? 3.5 : 2.1
    const H = big ? 2.7 : 2.05
    const D = big ? 0.48 : 0.46
    const T = 0.05
    const bayW = (W - T * (bays + 1)) / bays
    const step = (H - 0.1) / levels
    const rows = []
    // 위 단부터 왼쪽 → 오른쪽으로 꽂는다(책을 읽는 순서)
    for (let k = levels - 1; k >= 0; k--) {
      const y = 0.1 + k * step + (k > 0 ? 0.015 : 0)
      for (let b = 0; b < bays; b++) {
        const x0 = -W / 2 + T + b * (bayW + T) + 0.02
        rows.push({ y, x0, x1: x0 + bayW - 0.04, z: D / 2 - 0.02 })
      }
    }
    return {
      kind: big ? 'library' : 'smallShelf',
      w: W,
      d: D,
      height: H,
      topY: 0,
      levels,
      bays,
      thickness: T,
      stacks: [],
      stackCap: 0,
      rows,
      lamp: big ? null : { x: 0.72, y: H + 0.06, z: 0 },
      sideTable: -(W / 2 + 0.45),
    }
  }
  const big = bookCount > 6
  const w = big ? 2.6 : 1.6
  const d = big ? 1.0 : 0.8
  return {
    kind: big ? 'deskWide' : 'desk',
    w,
    d,
    height: 1.45,
    topY: 0.8,
    stacks: big
      ? [
          { x: -0.72, z: 0.14 },
          { x: -0.1, z: 0.18 },
        ]
      : [
          { x: -0.2, z: 0.08 },
          { x: 0.3, z: 0.04 },
        ],
    stackCap: big ? 5 : 4,
    rows: big ? [{ y: 0.8, x0: 0.26, x1: 1.27, z: -0.08 }] : [],
    lamp: { x: -w / 2 + 0.2, y: 0.8, z: -d / 2 + 0.16 },
    sideTable: null,
  }
}

/** 가구 무리(책 포함)의 중심 z. 뒷벽에 붙이되 WALL_GAP만큼 띄운다 */
export function furnitureZ(spec) {
  return BACK_Z + spec.d / 2 + WALL_GAP
}

/**
 * 책 자리 계산(가구 기준 좌표). 책상은 눕혀 쌓는 자리부터, 그다음 세워 꽂는 단, 그래도 남으면 가구 오른쪽 바닥에 쌓는다
 * (prd 4.4 "다 꽂히지 않는 책은 책상 옆 바닥에"). 순서는 책장 순서(sortOrder) 그대로.
 * @returns {{ places: Map<number, {x,y,z,rotY,flat,size}>, bookends: {x,y,z}[] }}
 */
export function layoutBooks(books, spec) {
  const places = new Map()
  const bookends = []
  const stackTotal = spec.stacks.length * spec.stackCap
  const heights = spec.stacks.map(() => spec.topY)
  const rest = []

  books.forEach((item, i) => {
    const size = bookSize(item)
    if (i < stackTotal) {
      const s = Math.floor(i / spec.stackCap)
      const y = heights[s] + size.t / 2
      heights[s] += size.t + 0.002
      places.set(item.shelfBookId, {
        x: spec.stacks[s].x + (size.jitter - 0.5) * 0.05,
        y,
        z: spec.stacks[s].z,
        rotY: (size.jitter - 0.5) * 0.35,
        flat: true,
        size,
      })
    } else {
      rest.push({ item, size })
    }
  })

  let r = 0
  let x = spec.rows[0]?.x0 ?? 0
  const floor = []
  const endRow = () => {
    const row = spec.rows[r]
    bookends.push({ x: x + 0.014, y: row.y + 0.13, z: row.z - 0.13 })
  }
  for (const { item, size } of rest) {
    if (r < spec.rows.length && x + size.t > spec.rows[r].x1) {
      endRow()
      r += 1
      if (r < spec.rows.length) x = spec.rows[r].x0
    }
    if (r >= spec.rows.length) {
      floor.push({ item, size })
      continue
    }
    const row = spec.rows[r]
    places.set(item.shelfBookId, { x: x + size.t / 2, y: row.y + size.h / 2, z: row.z - size.dp / 2, rotY: 0, flat: false, size })
    x += size.t + 0.004
  }
  if (r < spec.rows.length && rest.length > floor.length) endRow()

  // 가구 오른쪽 바닥에 8권씩 쌓기
  const pileX0 = spec.w / 2 + 0.4
  const pileHeights = []
  floor.forEach(({ item, size }, i) => {
    const p = Math.floor(i / 8)
    pileHeights[p] = pileHeights[p] ?? 0
    const y = pileHeights[p] + size.t / 2
    pileHeights[p] += size.t + 0.002
    places.set(item.shelfBookId, {
      x: pileX0 + p * 0.55 + (size.jitter - 0.5) * 0.05,
      y,
      z: 0.05 + (p % 2) * 0.12,
      rotY: (size.jitter - 0.5) * 0.4,
      flat: true,
      size,
    })
  })
  return { places, bookends }
}

/** 화면 비율에 따른 시야각. 폭/높이 < 0.8(세로 화면)이면 넓힌다(shelf-3d.md 2장) */
export function fovFor(aspect) {
  return aspect < 0.8 ? 46 : 36
}

/** 방 전체 시점: 눈높이 정면에서 뒷벽을 본다 */
export function homeView(aspect) {
  const z = aspect < 0.8 ? 9.2 : aspect < 1.25 ? 8.2 : 7.0
  const y = aspect < 0.8 ? 1.6 : aspect < 1.25 ? 1.5 : 1.45
  return { pos: [0, y, z], look: [0, 1.3, BACK_Z + 0.6] }
}

/** 가구 확대 시점: 가구가 화면을 채우고 책등 제목이 읽히는 거리 */
export function zoomView(spec, aspect) {
  const fov = fovFor(aspect)
  const tanH = Math.tan(((fov / 2) * Math.PI) / 180)
  const isDesk = spec.topY > 0
  const lookY = isDesk ? 1.02 : spec.height * 0.5
  const needH = isDesk ? 1.15 : spec.height * 1.08
  const needW = (spec.w + 0.1) * 1.1
  const dist = Math.max(needH / (2 * tanH), needW / (2 * tanH * aspect)) + spec.d / 2
  const z = furnitureZ(spec)
  return { pos: [0, lookY + (isDesk ? 0.45 : 0.2), z + dist], look: [0, lookY, z] }
}

/**
 * 지금 서버 자리(slot) 이름을 방 안의 위치로 옮긴다(world 좌표). 자유 배치(shelf-3d.md 6.2) API가 생기면
 * 아이템의 x·y·z를 그대로 쓰고 이 표는 기존 배치 표시에만 쓴다.
 * surface: 'top'(가구·협탁 위), 'wall'(뒷벽), 'window'(왼쪽 창턱), 'floor', 'ceiling'
 */
export function slotPosition(slot, spec) {
  const fz = furnitureZ(spec)
  const top = spec.topY > 0
  switch (slot) {
    case 'DESK_LEFT':
      return top
        ? { surface: 'top', pos: [-spec.w / 2 + 0.22, spec.topY, fz + spec.d / 2 - 0.2] }
        : { surface: 'top', pos: [spec.sideTable - 0.11, 0.62, fz + 0.12] }
    case 'DESK_RIGHT':
      return top
        ? { surface: 'top', pos: [spec.w / 2 - 0.14, spec.topY, fz + spec.d / 2 - 0.16] }
        : { surface: 'top', pos: [spec.sideTable + 0.11, 0.62, fz + 0.12] }
    case 'SHELF_TOP_1':
      return { surface: 'top', pos: [-spec.w / 2 + 0.4, spec.height + 0.06, fz] }
    case 'SHELF_TOP_2':
      return { surface: 'top', pos: [spec.kind === 'library' ? 0 : -0.05, spec.height + 0.06, fz] }
    case 'SHELF_TOP_3':
      return { surface: 'top', pos: [spec.w / 2 - 0.4, spec.height + 0.06, fz] }
    case 'WALL_1':
      return { surface: 'wall', pos: [-2.5, 2.15, BACK_Z + 0.02] }
    case 'WALL_2':
      return { surface: 'wall', pos: [2.5, 2.15, BACK_Z + 0.02] }
    case 'WALL_3':
      return { surface: 'wall', pos: [0, 3.0, BACK_Z + 0.02] }
    case 'WINDOW_1':
      return { surface: 'window', pos: [-HALF_X + 0.14, 1.36, BACK_Z + 1.55] }
    case 'WINDOW_2':
      return { surface: 'window', pos: [-HALF_X + 0.14, 1.36, BACK_Z + 2.65] }
    case 'FLOOR_1':
      return { surface: 'floor', pos: [-2.6, 0, BACK_Z + 1.5] }
    case 'FLOOR_2':
      return { surface: 'floor', pos: [3.0, 0, BACK_Z + 1.6] }
    case 'FLOOR_3':
      return { surface: 'floor', pos: [0, 0, BACK_Z + 2.7] }
    case 'CEILING_1':
      return { surface: 'ceiling', pos: [0, ROOM.height, BACK_Z + 1.9] }
    default:
      return null
  }
}
