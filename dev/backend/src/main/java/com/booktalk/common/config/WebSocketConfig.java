package com.booktalk.common.config;

import com.booktalk.common.websocket.StompErrorHandler;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * WebSocket + STOMP (api-spec.md 4.2, architecture.md 3.2). SockJS는 쓰지 않는다(2026-12-01).
 * 연결 주소 /ws, 보내기 /app/**, 받기 /topic/**·/user/queue/**. 브로커는 스프링 내장(서버 한 대 기준).
 * 연결·구독·보내기 인증은 chat 패키지의 StompAuthChannelInterceptor가 한다(StompInterceptorConfig에서 등록).
 * 하트비트: 10초마다 서로 신호를 보낸다(2026-12-03). 신호가 없으면 Cloudflare 터널이 약 2분 조용한 연결을
 * 끊어(코드 1006) 아무도 말하지 않는 대화방에서 연결이 사라지기 때문이다. 끊긴 연결도 이 신호로 빨리 정리된다.
 */
@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    /** 서버가 보내고(첫째) 받기를 기대하는(둘째) 하트비트 간격(ms). 프론트(useRoomSocket)도 같은 값을 쓴다. */
    private static final long[] HEARTBEAT_MS = {10_000, 10_000};

    private final CorsProperties corsProperties;
    private final ObjectMapper objectMapper;

    /** 하트비트를 보내고 검사하는 전용 스레드. 스레드 하나로 충분하다. */
    @Bean
    public ThreadPoolTaskScheduler wsHeartbeatScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(1);
        scheduler.setThreadNamePrefix("ws-heartbeat-");
        return scheduler;
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // WebSocket 연결은 REST와 달리 "같은 오리진이면 통과"하는 예외가 없고 허용 목록에 있는 오리진만 받는다(2026-12-03 확인).
        // 개발은 다른 오리진(5173)에서, 배포는 접속한 주소(예: 터널 주소) 자체가 Origin이라 둘 다 목록에 있어야 한다.
        // 그래서 REST CORS와 같은 목록을 쓰되 https://*.trycloudflare.com 같은 패턴도 받을 수 있게 패턴으로 등록한다.
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns(corsProperties.allowedOrigins().toArray(String[]::new));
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
        registry.enableSimpleBroker("/topic", "/queue")
                .setHeartbeatValue(HEARTBEAT_MS)
                .setTaskScheduler(wsHeartbeatScheduler());
        registry.setApplicationDestinationPrefixes("/app");
        registry.setUserDestinationPrefix("/user");
    }
}
