package com.booktalk.chat.websocket;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * 클라이언트에서 들어오는 STOMP 프레임에 인증 인터셉터를 건다.
 * 브로커 설정(common.config.WebSocketConfig)과 나눈 이유: 인터셉터가 chat 서비스를 부르므로,
 * common이 chat에 의존하지 않도록 등록을 chat 쪽에 둔다(스프링은 모든 WebSocketMessageBrokerConfigurer를 함께 적용).
 */
@Configuration
@RequiredArgsConstructor
public class StompInterceptorConfig implements WebSocketMessageBrokerConfigurer {

    private final StompAuthChannelInterceptor stompAuthChannelInterceptor;

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(stompAuthChannelInterceptor);
    }
}
