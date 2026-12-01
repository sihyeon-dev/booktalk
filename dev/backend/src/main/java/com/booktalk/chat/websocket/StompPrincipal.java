package com.booktalk.chat.websocket;

import java.security.Principal;

/**
 * STOMP 연결의 사용자. CONNECT 때 토큰에서 꺼내 세션에 붙인다.
 * 이름을 회원 id 문자열로 두어 /user/queue/errors가 회원별로 갈린다.
 */
public record StompPrincipal(Long memberId) implements Principal {

    @Override
    public String getName() {
        return String.valueOf(memberId);
    }
}
