import axios from 'axios'
import { getToken } from './tokenStorage'

// 백엔드 주소. 비밀 값이 아니므로 .env 없이 코드로 정한다(dev-setup.md 5장).
// 개발(npm run dev): 화면은 5173, 백엔드는 8080이라 오리진이 달라 서버 CORS가 5173을 허용한다. Vite 프록시는 쓰지 않는다.
// 배포(npm run build): 프록시(nginx)가 화면과 /api·/ws·/files를 한 주소로 묶어 주므로 같은 주소를 쓴다(빈 문자열).
export const API_BASE_URL = import.meta.env.DEV ? 'http://localhost:8080' : ''

/** 대화방 WebSocket 주소. 개발은 8080으로 직접, 배포는 접속한 주소(https면 wss)를 따른다. */
export function getWebSocketUrl() {
  if (API_BASE_URL) return `${API_BASE_URL.replace(/^http/, 'ws')}/ws`
  const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
  return `${protocol}//${window.location.host}/ws`
}

/**
 * 모든 API 오류를 api-spec.md 1.4 모양 { status, code, message, errors }로 맞춘 오류.
 * 화면은 code로 처리를 나눈다. 서버에 닿지 못한 경우는 status 0, code NETWORK_ERROR.
 */
export class ApiError extends Error {
  constructor({ status, code, message, errors }) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.code = code
    this.errors = errors ?? []
  }
}

const NETWORK_ERROR_MESSAGE = '서버에 연결하지 못했습니다. 잠시 후 다시 시도해 주세요.'
const UNKNOWN_ERROR_MESSAGE = '요청을 처리하지 못했습니다. 잠시 후 다시 시도해 주세요.'

function toApiError(error) {
  const response = error.response
  if (!response) {
    // 서버가 꺼져 있거나 CORS에서 막힌 경우: 응답 자체가 없다.
    return new ApiError({ status: 0, code: 'NETWORK_ERROR', message: NETWORK_ERROR_MESSAGE })
  }
  const body = response.data
  if (body && typeof body === 'object' && typeof body.code === 'string') {
    return new ApiError({
      status: body.status ?? response.status,
      code: body.code,
      message: body.message ?? UNKNOWN_ERROR_MESSAGE,
      errors: body.errors,
    })
  }
  return new ApiError({ status: response.status, code: 'UNKNOWN_ERROR', message: UNKNOWN_ERROR_MESSAGE })
}

// 401 LOGIN_REQUIRED를 받았을 때 부를 함수. 로그인 상태(AuthProvider)가 등록한다.
let unauthorizedHandler = null

/** @param {(usedToken: string | null) => void} handler 요청에 실었던 토큰(없었으면 null)을 받는다. */
export function setUnauthorizedHandler(handler) {
  unauthorizedHandler = handler
  return () => {
    if (unauthorizedHandler === handler) unauthorizedHandler = null
  }
}

export const api = axios.create({
  baseURL: API_BASE_URL,
  timeout: 15000,
  // 서버 CORS가 허용하는 헤더는 Authorization, Content-Type 둘뿐이다. 다른 사용자 정의 헤더를 넣지 않는다.
  // 쿠키를 쓰지 않으므로 withCredentials도 기본값(false) 그대로 둔다.
})

// 요청마다 저장된 토큰을 Authorization 헤더로 붙인다(api-spec.md 1.2).
api.interceptors.request.use((config) => {
  const token = getToken()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

// 오류를 ApiError로 바꾸고, 401 LOGIN_REQUIRED만 로그인 상태에 알린다.
// 같은 401이라도 LOGIN_FAILED(로그인 실패)는 로그인 영역이 직접 처리하므로 건드리지 않는다.
api.interceptors.response.use(
  (response) => response,
  (error) => {
    const apiError = toApiError(error)
    if (apiError.status === 401 && apiError.code === 'LOGIN_REQUIRED' && unauthorizedHandler) {
      const sent = error.config?.headers?.Authorization
      const usedToken = typeof sent === 'string' && sent.startsWith('Bearer ') ? sent.slice(7) : null
      unauthorizedHandler(usedToken)
    }
    return Promise.reject(apiError)
  },
)
