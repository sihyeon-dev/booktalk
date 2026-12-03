import { Client } from '@stomp/stompjs'
import { useCallback, useEffect, useEffectEvent, useRef, useState } from 'react'
import { getWebSocketUrl } from '../api/client'
import { getToken } from '../api/tokenStorage'

// SockJS 없이 순수 WebSocket에 STOMP를 올린다(api-spec.md 4.2).
const WS_URL = getWebSocketUrl()
const RECONNECT_DELAY_MS = 3000
// 다시 연결해도 같은 이유로 거부될 오류. 받으면 자동 재연결을 멈춘다(그대로 두면 3초마다 거부가 반복됨).
const FATAL_CODES = ['LOGIN_REQUIRED', 'NOT_PARTICIPANT', 'FORBIDDEN']

/**
 * 대화방 실시간 연결 (api-spec.md 4.2, architecture.md 3.2).
 *
 * - 연결할 때마다(처음·재연결) /topic/rooms/{roomId}와 /user/queue/errors를 다시 구독하고 onConnected를 부른다.
 *   재연결된 연결에는 이전 구독이 남아 있지 않고, 끊긴 사이의 메시지는 화면이 REST로 다시 불러와 채운다.
 * - 토큰은 연결을 시도할 때마다 저장소에서 다시 읽는다.
 * - StrictMode에서 effect가 두 번 돌면 연결도 두 번 만들어지므로, 콜백은 자기 연결이 지금 연결일 때만 상태를 바꾼다.
 *
 * @returns {{ status: 'connecting' | 'connected' | 'reconnecting' | 'closed', send: (content: string) => boolean }}
 */
export function useRoomSocket(roomId, { enabled, onMessage, onSendError, onConnected, onFatal }) {
  const [status, setStatus] = useState('connecting')
  const clientRef = useRef(null)

  // 콜백은 매 렌더 바뀌어도 연결을 다시 만들지 않도록 effect 이벤트로 감싼다.
  const handleMessage = useEffectEvent((payload) => onMessage?.(payload))
  const handleSendError = useEffectEvent((error) => onSendError?.(error))
  const handleConnected = useEffectEvent(() => onConnected?.())
  const handleFatal = useEffectEvent((code) => onFatal?.(code))

  useEffect(() => {
    if (!enabled) return undefined
    const client = new Client({
      brokerURL: WS_URL,
      reconnectDelay: RECONNECT_DELAY_MS,
      // 10초마다 서로 신호를 보낸다(서버 WebSocketConfig와 같은 값). 조용한 연결을 터널이 약 2분 뒤 끊기 때문이다(deploy.md 4.6).
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
      beforeConnect: (c) => {
        c.connectHeaders = { Authorization: `Bearer ${getToken() ?? ''}` }
      },
      onConnect: () => {
        if (clientRef.current !== client) return
        client.subscribe(`/topic/rooms/${roomId}`, (frame) => handleMessage(JSON.parse(frame.body)))
        client.subscribe('/user/queue/errors', (frame) => handleSendError(JSON.parse(frame.body)))
        setStatus('connected')
        handleConnected()
      },
      onStompError: (frame) => {
        const code = frame.headers.message
        if (!FATAL_CODES.includes(code)) return
        client.deactivate()
        if (clientRef.current !== client) return
        setStatus('closed')
        handleFatal(code)
      },
      onWebSocketClose: () => {
        if (clientRef.current === client && client.active) setStatus('reconnecting')
      },
    })
    clientRef.current = client
    client.activate()
    return () => {
      clientRef.current = null
      client.deactivate()
    }
  }, [enabled, roomId])

  /** 연결돼 있을 때만 보낸다(끊긴 상태에서 publish하면 예외). 보냈으면 true. */
  const send = useCallback(
    (content) => {
      const client = clientRef.current
      if (!client?.connected) return false
      client.publish({
        destination: `/app/rooms/${roomId}/messages`,
        body: JSON.stringify({ content }),
        headers: { 'content-type': 'application/json' },
      })
      return true
    },
    [roomId],
  )

  return { status, send }
}
