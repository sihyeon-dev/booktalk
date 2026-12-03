// 3D 모델과 방 질감 (shelf-3d.md 7장 "모델").
// 시안 「북톡 3D 서재」와 같은 파일을 dev/frontend/public/shelf3d/ 에 두고 불러온다(2026-12-03 사용자가 저장소에 올리기로 함).
// - models/*.model.json: glb를 "숫자 목록 JSON(모양) + JPG(질감)"로 풀어 둔 파일. 바닥 가운데 원점, 앞면 +z, 미터 단위
// - models/*.glb: Blender로 직접 만든 소품(스탠드·안락의자·꽃병·협탁·액자, 2026-12-03 사용자가 이 소품만 남기기로 함). GLTFLoader로 읽는다
// - textures/*.jpg: 바닥·판벽·회벽 실사 질감(color·normal·roughness·AO)
// 못 불러오면(파일 없음, 네트워크 오류) 코드로 만든 기본 도형과 캔버스 무늬를 그대로 쓴다.

import { useEffect, useState } from 'react'
import * as THREE from 'three'
import { GLTFLoader } from 'three/examples/jsm/loaders/GLTFLoader.js'

const BASE = `${import.meta.env.BASE_URL}shelf3d/`

/** 모델 이름 → 파일. 성장 단계 가구 키는 roomSpec.furnitureSpec의 kind와 같다 */
export const MODEL_FILES = {
  desk: 'models/desk-small.model.json',
  deskWide: 'models/desk-large.model.json',
  smallShelf: 'models/bookshelf-small.model.json',
  library: 'models/bookshelf-large.model.json',
  book: 'models/book.model.json',
  // 꾸미기 아이템(Blender 소품, 바닥 가운데 원점·액자는 뒷면 가운데 원점, 앞면 +z)
  armchair: 'models/armchair.glb',
  frame: 'models/picture-frame.glb',
  floorLamp: 'models/floor-lamp.glb',
  vase: 'models/vase.glb',
  sideTable: 'models/side-table.glb',
}

/** Blender에서 내보낸 glb. 메시마다 그림자를 켠다 */
async function loadGlb(url) {
  const gltf = await new GLTFLoader().loadAsync(url)
  gltf.scene.traverse((o) => {
    if (o.isMesh) {
      o.castShadow = true
      o.receiveShadow = true
    }
  })
  return gltf.scene
}

const ATTR_NAME = { POSITION: ['position', 3], NORMAL: ['normal', 3], TEXCOORD_0: ['uv', 2], TEXCOORD_1: ['uv1', 2] }

/** 시안의 buildModel을 옮긴 것: JSON의 재질·메시·노드로 three 장면을 만든다 */
async function buildModel(url) {
  const res = await fetch(url)
  if (!res.ok) throw new Error(`model ${res.status}`)
  const data = await res.json()
  const base = url.slice(0, url.lastIndexOf('/') + 1)
  const loader = new THREE.TextureLoader()
  const cache = {}
  const tex = (info, srgb) => {
    const key = `${info.file}|${srgb}|${info.texCoord}`
    if (!cache[key]) {
      const t = loader.load(base + info.file)
      t.flipY = false
      t.wrapS = t.wrapT = THREE.RepeatWrapping
      t.anisotropy = 8
      t.channel = info.texCoord || 0
      if (srgb) t.colorSpace = THREE.SRGBColorSpace
      cache[key] = t
    }
    return cache[key]
  }
  const mats = data.materials.map((m) => {
    const mt = new THREE.MeshStandardMaterial({
      name: m.name,
      metalness: m.metallic,
      roughness: m.roughness,
      side: m.doubleSided ? THREE.DoubleSide : THREE.FrontSide,
    })
    mt.color.setRGB(m.color[0], m.color[1], m.color[2])
    if (m.blend || m.color[3] < 1) {
      mt.transparent = true
      mt.opacity = m.color[3]
    }
    if (m.emissive) {
      mt.emissive.setRGB(m.emissive[0], m.emissive[1], m.emissive[2])
      mt.emissiveIntensity = m.emissiveStrength || 1
    }
    const mp = m.maps || {}
    if (mp.map) mt.map = tex(mp.map, true)
    if (mp.emissiveMap) mt.emissiveMap = tex(mp.emissiveMap, true)
    if (mp.normalMap) {
      mt.normalMap = tex(mp.normalMap, false)
      if (m.normalScale) mt.normalScale.set(m.normalScale, m.normalScale)
    }
    if (mp.metalRough) {
      mt.roughnessMap = tex(mp.metalRough, false)
      mt.metalnessMap = mt.roughnessMap
    }
    if (mp.aoMap) mt.aoMap = tex(mp.aoMap, false)
    return mt
  })
  const meshes = data.meshes.map((prims) =>
    prims.map((p) => {
      const g = new THREE.BufferGeometry()
      for (const [k, [name, size]] of Object.entries(ATTR_NAME)) {
        if (p.attr[k]) g.setAttribute(name, new THREE.Float32BufferAttribute(p.attr[k], size))
      }
      if (p.attr.COLOR_0) g.setAttribute('color', new THREE.Float32BufferAttribute(p.attr.COLOR_0, p.attr.COLOR_SIZE || 4))
      if (p.index) g.setIndex(p.index)
      if (!p.attr.NORMAL) g.computeVertexNormals()
      return { g, material: p.material, vc: Boolean(p.attr.COLOR_0) }
    }),
  )
  const make = (i) => {
    const n = data.nodes[i]
    const o = new THREE.Group()
    o.name = n.name || ''
    if (n.mesh != null) {
      for (const pr of meshes[n.mesh]) {
        const mt = pr.material != null ? mats[pr.material] : new THREE.MeshStandardMaterial()
        if (pr.vc) mt.vertexColors = true
        const mesh = new THREE.Mesh(pr.g, mt)
        mesh.castShadow = true
        mesh.receiveShadow = true
        o.add(mesh)
      }
    }
    if (n.matrix) {
      o.matrix.fromArray(n.matrix)
      o.matrix.decompose(o.position, o.quaternion, o.scale)
    } else {
      if (n.t) o.position.fromArray(n.t)
      if (n.r) o.quaternion.fromArray(n.r)
      if (n.s) o.scale.fromArray(n.s)
    }
    for (const c of n.children || []) o.add(make(c))
    return o
  }
  const root = new THREE.Group()
  for (const i of data.scene) root.add(make(i))
  return root
}

const loading = new Map()

/** 모델 한 번만 불러온다. 실패하면 null(기본 도형을 씀) */
export function loadModel(key) {
  if (!loading.has(key)) {
    const file = MODEL_FILES[key]
    const load = file?.endsWith('.glb') ? loadGlb : buildModel
    loading.set(key, file ? load(BASE + file).catch(() => null) : Promise.resolve(null))
  }
  return loading.get(key)
}

/** 모델 원본(복제하지 않음). 불러오는 중이거나 실패하면 null */
export function useModelSource(key) {
  const [state, setState] = useState({ key, model: null })
  useEffect(() => {
    let alive = true
    loadModel(key).then((model) => alive && setState({ key, model }))
    return () => {
      alive = false
    }
  }, [key])
  return state.key === key ? state.model : null
}

/** 장면에 놓을 모델 복제본. 메시·재질은 원본과 함께 쓴다 */
export function useModel(key) {
  const source = useModelSource(key)
  const [clone, setClone] = useState({ source: null, object: null })
  if (source !== clone.source) setClone({ source, object: source ? source.clone(true) : null })
  return clone.object
}

/** 방 질감 세트(바닥·회벽·판벽). 하나라도 못 불러오면 null */
let roomTexturesPromise = null
export function loadRoomTextures() {
  if (!roomTexturesPromise) {
    const loader = new THREE.TextureLoader()
    const load = async (name, srgb) => {
      const t = await loader.loadAsync(`${BASE}textures/${name}.jpg`)
      t.wrapS = t.wrapT = THREE.RepeatWrapping
      t.anisotropy = 8
      if (srgb) t.colorSpace = THREE.SRGBColorSpace
      return t
    }
    const set = async (name) => {
      const [color, normal, rough, ao] = await Promise.all([
        load(`${name}_color`, true),
        load(`${name}_normal`),
        load(`${name}_rough`),
        load(`${name}_ao`),
      ])
      return { color, normal, rough, ao }
    }
    roomTexturesPromise = Promise.all([set('floor-wood'), set('wall-plaster'), set('wainscot-wood')]).then(
      ([floor, wall, wains]) => ({ floor, wall, wains }),
      () => null,
    )
  }
  return roomTexturesPromise
}
