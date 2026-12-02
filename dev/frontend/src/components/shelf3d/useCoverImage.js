import { useEffect, useState } from 'react'
import { loadCoverImage } from './textures'

/**
 * 서재 표지 이미지(불러왔으면 Image, 아니면 null). 직접 올린 표지(UPLOAD, 북톡 서버)만 불러온다.
 * 카카오 표지(KAKAO)는 이미지 서버가 CORS를 허용하지 않아 WebGL 텍스처로 쓸 수 없으므로(2026-12-03 확인)
 * 불러오지 않고 책등 색 표지로 그린다(shelf-3d.md 7장, 필요하면 백엔드 이미지 프록시).
 */
export function useCoverImage(item) {
  const url = item.coverSource === 'UPLOAD' ? item.coverUrl : null
  const [loaded, setLoaded] = useState({ url: null, img: null })
  useEffect(() => {
    let alive = true
    loadCoverImage(url).then((img) => {
      if (alive) setLoaded({ url, img })
    })
    return () => {
      alive = false
    }
  }, [url])
  return loaded.url === url ? loaded.img : null
}
