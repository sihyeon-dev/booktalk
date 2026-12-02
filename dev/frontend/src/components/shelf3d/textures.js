// 3D 서재의 캔버스 텍스처(shelf-3d.md 5.1·7장). 질감 이미지 파일을 쓰지 않고 모두 캔버스에 그린다.
// 책등·표지·펼친 쪽은 책 정보가 바뀔 때만 다시 그린다(부르는 쪽이 useMemo 키로 관리하고 dispose한다).

import * as THREE from 'three'
import { formatDate } from '../bookFormat'
import { readStatusLabel } from '../shelf/shelfFormat'
import { bookColor, isLightColor } from './roomSpec'

const SERIF = 'Hahmlet, "Noto Serif KR", serif'
const SANS = '"IBM Plex Sans KR", "Malgun Gothic", sans-serif'
const PEN = '"Nanum Pen Script", "IBM Plex Sans KR", cursive'

/** 손글씨·제목 글꼴을 불러온 뒤 그리게 한다. 못 불러오면 그냥 넘어가 본문 글꼴로 그린다 */
export const fontsReady =
  typeof document === 'undefined' || !document.fonts
    ? Promise.resolve()
    : Promise.all([
        document.fonts.load(`34px ${PEN}`),
        document.fonts.load(`700 34px ${SERIF}`),
        document.fonts.load(`500 18px ${SANS}`),
      ]).then(
        () => undefined,
        () => undefined,
      )

export function canvasTexture(w, h, draw, { repeat } = {}) {
  const canvas = document.createElement('canvas')
  canvas.width = w
  canvas.height = h
  draw(canvas.getContext('2d'), w, h)
  const texture = new THREE.CanvasTexture(canvas)
  texture.colorSpace = THREE.SRGBColorSpace
  texture.anisotropy = 4
  if (repeat) {
    texture.wrapS = THREE.RepeatWrapping
    texture.wrapT = THREE.RepeatWrapping
    texture.repeat.set(repeat[0], repeat[1])
  }
  return texture
}

export function rng(seed) {
  let a = seed >>> 0
  return () => {
    a = (a + 0x6d2b79f5) | 0
    let t = Math.imul(a ^ (a >>> 15), 1 | a)
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296
  }
}

export function wrapLines(ctx, text, maxWidth) {
  const out = []
  let line = ''
  for (const ch of text) {
    const next = line + ch
    if (line && ctx.measureText(next).width > maxWidth) {
      out.push(line.trimEnd())
      line = ch === ' ' ? '' : ch
    } else {
      line = next
    }
  }
  if (line) out.push(line)
  return out
}

/** 마루 바닥 무늬 */
export function plankTexture(repeat) {
  const r = rng(42)
  return canvasTexture(
    1024,
    1024,
    (x, w, h) => {
      const rows = 8
      const rh = h / rows
      for (let i = 0; i < rows; i++) {
        let px = -r() * 400
        while (px < w) {
          const len = 320 + r() * 380
          x.fillStyle = `hsl(${28 + r() * 6}, ${34 + r() * 8}%, ${56 + r() * 10}%)`
          x.fillRect(px, i * rh, len, rh)
          x.strokeStyle = 'rgba(90,60,30,.10)'
          x.lineWidth = 2
          for (let g = 0; g < 5; g++) {
            const gy = i * rh + 12 + r() * (rh - 24)
            x.beginPath()
            x.moveTo(px, gy)
            x.bezierCurveTo(px + len * 0.3, gy + 6, px + len * 0.6, gy - 6, px + len, gy + 2)
            x.stroke()
          }
          x.fillStyle = 'rgba(70,45,25,.45)'
          x.fillRect(px, i * rh, 3, rh)
          px += len
        }
        x.fillStyle = 'rgba(70,45,25,.5)'
        x.fillRect(0, i * rh, w, 3)
      }
    },
    { repeat },
  )
}

/** 회벽: 아주 옅은 얼룩 */
export function plasterTexture(repeat, base = '#efe9df') {
  const r = rng(9)
  return canvasTexture(
    512,
    512,
    (x, w, h) => {
      x.fillStyle = base
      x.fillRect(0, 0, w, h)
      for (let i = 0; i < 900; i++) {
        x.fillStyle = r() < 0.5 ? 'rgba(120,100,70,.035)' : 'rgba(255,255,255,.05)'
        const s = 2 + r() * 10
        x.fillRect(r() * w, r() * h, s, s)
      }
    },
    { repeat },
  )
}

/** 판벽: 세로 널 */
export function wainscotTexture(repeat) {
  return canvasTexture(
    512,
    256,
    (x, w, h) => {
      x.fillStyle = '#d6cab6'
      x.fillRect(0, 0, w, h)
      for (let i = 0; i < 8; i++) {
        x.fillStyle = 'rgba(90,70,40,.18)'
        x.fillRect((i * w) / 8, 0, 3, h)
        x.fillStyle = 'rgba(255,255,255,.18)'
        x.fillRect((i * w) / 8 + 3, 0, 2, h)
      }
    },
    { repeat },
  )
}

/** 책등: 책등 색 + 위아래 띠 + 세로 제목 */
/** fontsKey는 글꼴을 불러온 뒤 다시 그리게 하는 값(그리기에는 쓰지 않음) */
export function spineTexture(item, fontsKey) { // eslint-disable-line no-unused-vars
  const color = bookColor(item)
  const light = isLightColor(color)
  return canvasTexture(64, 512, (x, w, h) => {
    x.fillStyle = color
    x.fillRect(0, 0, w, h)
    x.fillStyle = light ? 'rgba(27,30,36,.5)' : 'rgba(233,205,140,.85)'
    x.fillRect(0, 34, w, 5)
    x.fillRect(0, h - 42, w, 5)
    x.save()
    x.translate(w / 2, h / 2)
    x.rotate(Math.PI / 2)
    x.fillStyle = light ? '#1b1e24' : '#f6f1e7'
    x.font = `700 32px ${SERIF}`
    x.textAlign = 'center'
    x.textBaseline = 'middle'
    x.fillText(item.book.title, 0, 2, h - 110)
    x.restore()
    const g = x.createLinearGradient(0, 0, w, 0)
    g.addColorStop(0, 'rgba(0,0,0,.22)')
    g.addColorStop(0.3, 'rgba(255,255,255,.07)')
    g.addColorStop(1, 'rgba(0,0,0,.22)')
    x.fillStyle = g
    x.fillRect(0, 0, w, h)
  })
}

function drawImageCover(x, img, w, h) {
  const s = Math.max(w / img.width, h / img.height)
  const dw = img.width * s
  const dh = img.height * s
  x.drawImage(img, (w - dw) / 2, (h - dh) / 2, dw, dh)
}

/**
 * 표지. 서재 표지 이미지(img, 불러왔으면)를 쓰고, 없거나 막히면 책등 색 + 제목 표지(shelf-3d.md 5.1).
 * size: 'small'(책장에 꽂힌 책) | 'large'(크게 보기)
 */
export function coverTexture(item, img, size = 'small') {
  const large = size === 'large'
  const [w, h] = large ? [512, 720] : [160, 224]
  const color = bookColor(item)
  const light = isLightColor(color)
  return canvasTexture(w, h, (x) => {
    if (img) {
      drawImageCover(x, img, w, h)
    } else {
      x.fillStyle = color
      x.fillRect(0, 0, w, h)
      const m = large ? 44 : 12
      x.strokeStyle = light ? 'rgba(27,30,36,.35)' : 'rgba(233,205,140,.75)'
      x.lineWidth = large ? 4 : 3
      x.strokeRect(m, m, w - m * 2, h - m * 2)
      if (large) {
        x.fillStyle = light ? '#1b1e24' : '#f6f1e7'
        x.textAlign = 'center'
        x.font = `700 50px ${SERIF}`
        const lines = wrapLines(x, item.book.title, w - 150).slice(0, 3)
        let y = 250 - (lines.length - 1) * 30
        for (const l of lines) {
          x.fillText(l, w / 2, y)
          y += 62
        }
        x.globalAlpha = 0.85
        x.font = `500 26px ${SANS}`
        if (item.book.author) x.fillText(item.book.author, w / 2, y + 28)
        x.globalAlpha = 0.6
        x.font = `600 20px ${SANS}`
        x.fillText('BOOKTALK', w / 2, h - 84)
        x.globalAlpha = 1
      } else {
        x.fillStyle = light ? 'rgba(27,30,36,.18)' : 'rgba(255,255,255,.16)'
        x.fillRect(30, 60, w - 60, 46)
      }
    }
    const g = x.createLinearGradient(0, 0, w, 0)
    g.addColorStop(0, 'rgba(0,0,0,.28)')
    g.addColorStop(0.06, 'rgba(255,255,255,.1)')
    g.addColorStop(0.1, 'rgba(0,0,0,0)')
    x.fillStyle = g
    x.fillRect(0, 0, w, h)
  })
}

function paper(x, w, h, gutterRight) {
  x.fillStyle = '#f8f2e4'
  x.fillRect(0, 0, w, h)
  const g = gutterRight ? x.createLinearGradient(w, 0, w - 70, 0) : x.createLinearGradient(0, 0, 70, 0)
  g.addColorStop(0, 'rgba(90,70,40,.24)')
  g.addColorStop(1, 'rgba(90,70,40,0)')
  x.fillStyle = g
  x.fillRect(0, 0, w, h)
  x.strokeStyle = 'rgba(120,100,70,.13)'
  x.lineWidth = 1.5
  for (let y = 150; y < h - 60; y += 40) {
    x.beginPath()
    x.moveTo(44, y)
    x.lineTo(w - 44, y)
    x.stroke()
  }
}

const STATUS_COLOR = { DONE: '#2f5d50', READING: '#b2441a', BEFORE: '#4b3f6b' }

/** 펼친 책 왼쪽 쪽: 독서 기록(제목, 저자, 상태, 기간, 회독 수, 한줄평). 값은 모두 서재 책 한 권 응답에 있다 */
export function recordPageTexture(item) {
  return canvasTexture(512, 720, (x, w, h) => {
    paper(x, w, h, true)
    x.fillStyle = '#5a606b'
    x.font = `600 16px ${SANS}`
    x.fillText('나의 독서 기록', 48, 62)
    x.fillStyle = '#1b1e24'
    x.font = `700 30px ${SERIF}`
    let y = 106
    for (const l of wrapLines(x, item.book.title, w - 96).slice(0, 2)) {
      x.fillText(l, 48, y)
      y += 38
    }
    x.fillStyle = '#5a606b'
    x.font = `500 18px ${SANS}`
    if (item.book.author) {
      x.fillText(item.book.author, 48, y)
      y += 40
    } else {
      y += 8
    }
    x.fillStyle = STATUS_COLOR[item.readStatus] ?? '#5a606b'
    x.font = `600 20px ${SANS}`
    x.fillText(readStatusLabel(item.readStatus), 48, y)
    y += 36
    x.fillStyle = '#3a3f47'
    x.font = `500 18px ${SANS}`
    const lines = []
    if (item.readCount > 0) {
      lines.push(`완독 ${item.readCount}회`)
      if (item.lastFinishedDate) lines.push(`최근 완독 ${formatDate(item.lastFinishedDate)}`)
    } else {
      lines.push('아직 완독 기록이 없어요')
    }
    for (const l of lines) {
      x.fillText(l, 48, y)
      y += 30
    }
    y += 34
    x.fillStyle = '#5a606b'
    x.font = `600 16px ${SANS}`
    x.fillText('한줄평', 48, y)
    y += 44
    x.font = `34px ${PEN}`
    if (item.oneLineReview) {
      x.fillStyle = '#26365a'
      for (const l of wrapLines(x, `“${item.oneLineReview}”`, w - 96).slice(0, 5)) {
        x.fillText(l, 48, y)
        y += 40
      }
    } else {
      x.fillStyle = '#8a8f98'
      x.fillText('아직 한줄평이 없어요', 48, y)
    }
    x.fillStyle = '#b0a58f'
    x.font = `15px ${SANS}`
    x.fillText('1', 48, h - 30)
  })
}

/**
 * 펼친 책 오른쪽 쪽: 이 책의 독서 노트 최신순(날짜·쪽수·구절·생각). 쪽에 다 안 들어가는 노트는 다음 쪽으로 넘긴다.
 * notes: null(불러오는 중) | 'error' | 노트 배열. page: 0부터. 반환: { texture, pageCount }
 */
export function notesPageTexture(notes, page = 0) {
  const pages = []
  const texture = canvasTexture(512, 720, (x, w, h) => {
    paper(x, w, h, false)
    x.fillStyle = '#5a606b'
    x.font = `600 16px ${SANS}`
    if (notes === null) {
      x.fillText('독서 노트', 48, 62)
      x.fillStyle = '#8a8f98'
      x.font = `32px ${PEN}`
      x.fillText('노트를 펼치는 중…', 48, 150)
      return
    }
    if (notes === 'error') {
      x.fillText('독서 노트', 48, 62)
      x.fillStyle = '#b42318'
      x.font = `30px ${PEN}`
      x.fillText('노트를 불러오지 못했어요', 48, 150)
      return
    }
    if (notes.length === 0) {
      x.fillText('독서 노트', 48, 62)
      x.fillStyle = '#8a8f98'
      x.font = `34px ${PEN}`
      wrapLines(x, '아직 남긴 메모가 없어요. 아래 "메모 쓰기"로 첫 메모를 남겨 보세요.', w - 96).forEach((l, i) =>
        x.fillText(l, 48, 150 + i * 40),
      )
      return
    }
    // 쪽 나누기: 노트마다 줄 수를 재서 쪽에 채운다(긴 노트는 앞 6줄만, 전체는 "노트 전체" 화면)
    const blocks = notes.map((n) => {
      x.font = `500 17px ${SANS}`
      const meta = [n.createdAt?.slice(0, 10).replaceAll('-', '.'), n.page ? `p.${n.page}` : null].filter(Boolean).join('  ·  ')
      x.font = `italic 19px ${SERIF}`
      const quote = n.quote ? wrapLines(x, `“${n.quote}”`, w - 96).slice(0, 3) : []
      x.font = `34px ${PEN}`
      const thought = wrapLines(x, n.thought ?? '', w - 96)
      const cut = thought.length > 6
      const lines = cut ? [...thought.slice(0, 5), `${thought[5].slice(0, -1)}…`] : thought
      return { meta, quote, lines, height: 30 + quote.length * 28 + lines.length * 40 + 30 }
    })
    let cur = []
    let used = 0
    const room = h - 112 - 70
    for (const b of blocks) {
      if (cur.length && used + b.height > room) {
        pages.push(cur)
        cur = []
        used = 0
      }
      cur.push(b)
      used += b.height
    }
    if (cur.length) pages.push(cur)
    const show = pages[Math.min(page, pages.length - 1)] ?? []
    x.font = `600 16px ${SANS}`
    x.fillText(`독서 노트 ${notes.length}개`, 48, 62)
    let y = 112
    for (const b of show) {
      x.fillStyle = '#9a8a70'
      x.font = `500 17px ${SANS}`
      x.fillText(b.meta, 48, y)
      y += 30
      x.fillStyle = '#5a4a30'
      x.font = `italic 19px ${SERIF}`
      for (const l of b.quote) {
        x.fillText(l, 48, y)
        y += 28
      }
      x.fillStyle = '#26365a'
      x.font = `34px ${PEN}`
      for (const l of b.lines) {
        x.fillText(l, 48, y + 6)
        y += 40
      }
      y += 30
    }
    x.fillStyle = '#b0a58f'
    x.font = `15px ${SANS}`
    x.textAlign = 'right'
    x.fillText(pages.length > 1 ? `${page + 2}  (${page + 1}/${pages.length})` : '2', w - 48, h - 30)
  })
  return { texture, pageCount: Math.max(1, pages.length) }
}

/** 러그·액자 그림 같은 소품 무늬 */
export function rugTexture() {
  return canvasTexture(512, 512, (x, w) => {
    const rings = ['#e9dfcc', '#7a2e3a', '#e9dfcc', '#c9a24a', '#efe6d6', '#2e4a6b', '#efe6d6', '#7a2e3a', '#e9dfcc']
    rings.forEach((c, i) => {
      x.fillStyle = c
      x.beginPath()
      x.arc(w / 2, w / 2, w / 2 - i * 26, 0, Math.PI * 2)
      x.fill()
    })
  })
}

export function paintingTexture() {
  return canvasTexture(300, 210, (x, w, h) => {
    const g = x.createLinearGradient(0, 0, 0, h)
    g.addColorStop(0, '#9fc3d9')
    g.addColorStop(0.7, '#f2d7b6')
    x.fillStyle = g
    x.fillRect(0, 0, w, h)
    x.fillStyle = '#e8622c'
    x.beginPath()
    x.arc(w * 0.68, h * 0.42, 26, 0, Math.PI * 2)
    x.fill()
    x.fillStyle = '#2f5d50'
    x.beginPath()
    x.moveTo(0, h * 0.85)
    x.quadraticCurveTo(w * 0.45, h * 0.66, w, h * 0.86)
    x.lineTo(w, h)
    x.lineTo(0, h)
    x.fill()
  })
}

export function clockFaceTexture() {
  return canvasTexture(256, 256, (x, w) => {
    x.fillStyle = '#f8f4ea'
    x.beginPath()
    x.arc(w / 2, w / 2, w / 2 - 4, 0, Math.PI * 2)
    x.fill()
    x.fillStyle = '#1b1e24'
    for (let i = 0; i < 12; i++) {
      const a = (i / 12) * Math.PI * 2
      x.fillRect(w / 2 + Math.cos(a) * 100 - 4, w / 2 + Math.sin(a) * 100 - 4, 8, 8)
    }
    x.strokeStyle = '#1b1e24'
    x.lineWidth = 8
    x.beginPath()
    x.moveTo(w / 2, w / 2)
    x.lineTo(w / 2, 60)
    x.moveTo(w / 2, w / 2)
    x.lineTo(w / 2 + 50, w / 2 + 20)
    x.stroke()
  })
}

export function nameplateTexture(name) {
  return canvasTexture(512, 128, (x, w, h) => {
    x.fillStyle = '#c9a24a'
    x.fillRect(0, 0, w, h)
    x.strokeStyle = '#7a5a1a'
    x.lineWidth = 6
    x.strokeRect(10, 10, w - 20, h - 20)
    x.fillStyle = '#3a2a0a'
    x.font = `700 48px ${SERIF}`
    x.textAlign = 'center'
    x.textBaseline = 'middle'
    x.fillText(name, w / 2, h / 2 + 2, w - 60)
  })
}

export function globeTexture() {
  const r = rng(7)
  return canvasTexture(256, 128, (x, w, h) => {
    x.fillStyle = '#4f86b5'
    x.fillRect(0, 0, w, h)
    x.fillStyle = '#9cbf7a'
    for (let i = 0; i < 26; i++) {
      x.beginPath()
      x.ellipse(r() * w, 20 + r() * (h - 40), 8 + r() * 22, 5 + r() * 14, r() * 3, 0, Math.PI * 2)
      x.fill()
    }
  })
}

export function stainedGlassTexture() {
  const colors = ['#7a2e3a', '#2e4a6b', '#c9a24a', '#2f5d50', '#4b3f6b']
  const r = rng(3)
  return canvasTexture(256, 384, (x, w, h) => {
    for (let gy = 0; gy < h; gy += 48) {
      for (let gx = 0; gx < w; gx += 64) {
        x.fillStyle = colors[Math.floor(r() * colors.length)]
        x.fillRect(gx, gy, 64, 48)
      }
    }
    x.strokeStyle = '#1b1e24'
    x.lineWidth = 5
    for (let gy = 0; gy <= h; gy += 48) {
      x.beginPath()
      x.moveTo(0, gy)
      x.lineTo(w, gy)
      x.stroke()
    }
    for (let gx = 0; gx <= w; gx += 64) {
      x.beginPath()
      x.moveTo(gx, 0)
      x.lineTo(gx, h)
      x.stroke()
    }
  })
}

/**
 * 표지 이미지 불러오기. WebGL 텍스처로 쓰려면 이미지 서버가 CORS를 허용해야 해서 crossOrigin으로 불러오고,
 * 막히거나 실패하면 null(책등 색 표지로 그림, shelf-3d.md 7장). 같은 주소는 한 번만 불러온다.
 */
const imageCache = new Map()
export function loadCoverImage(url) {
  if (!url) return Promise.resolve(null)
  if (!imageCache.has(url)) {
    imageCache.set(
      url,
      new Promise((resolve) => {
        const img = new Image()
        img.crossOrigin = 'anonymous'
        img.referrerPolicy = 'no-referrer'
        img.onload = () => resolve(img)
        img.onerror = () => resolve(null)
        img.src = url
      }),
    )
  }
  return imageCache.get(url)
}
