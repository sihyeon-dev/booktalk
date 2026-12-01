package com.booktalk.common.config;

import com.booktalk.common.websocket.StompErrorHandler;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * WebSocket + STOMP (api-spec.md 4.2, architecture.md 3.2). SockJS는 쓰지 않는다(2026-12-01).
 * 연결 주소 /ws, 보내기 /app/**, 받기 /topic/**·/user/queue/**. 브로커는 스프링 내장(서버 한 대 기준).
 * 연결·구독·보내기 인증은 chat 패키지의 StompAuthChannelInterceptor가 한다(StompInterceptorConfig에서 등록).
 * 하트비트는 아직 두지 않는다(미확정). 끊긴 연결은 WebSocket 종료로 정리된다.
 */
@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final CorsProperties corsProperties;
    private final ObjectMapper objectMapper;

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // 브라우저는 다른 오리진(5173)에서 연결하므로 REST CORS와 같은 오리진만 허용한다.
        registry.addEndpoint("/ws")
                .setAllowedOrigins(corsProperties.allowedOrigins().toArray(String[]::new));
        // 받는 쪽 순서 보장(setPreserveReceiveOrder)은 켜지 않는다(2026-12-01). 켜면 프레임을 별도 대기열에서 처리하는데,
        // 그 대기열이 인터셉터의 거부 예외를 로그만 남기고 삼켜 클라이언트에 ERROR 프레임이 가지 않는다(구독 실패를 모름).
        // 대가: 같은 연결이 몇 ms 안에 연달아 보낸 프레임은 처리 순서가 바뀔 수 있다(사람이 치는 속도에서는 드묾).
        // 거부를 ERROR 프레임(message = 오류 코드, 본문 = 오류 JSON)으로 알린다.
        registry.setErrorHandler(new StompErrorHandler(objectMapper));
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        // 한 연결로 나가는 메시지도 발행한 순서대로 보낸다(채팅 순서가 화면에서 뒤바뀌지 않게).
        registry.setPreservePublishOrder(true);
        registry.enableSimpleBroker("/topic", "/queue");
        registry.setApplicationDestinationPrefixes("/app");
        registry.setUserDestinationPrefix("/user");
    }
}
