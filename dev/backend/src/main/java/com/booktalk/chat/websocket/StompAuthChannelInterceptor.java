package com.booktalk.chat.websocket;

import com.booktalk.auth.jwt.JwtTokenProvider;
import com.booktalk.chat.service.ChatRoomService;
import com.booktalk.common.exception.ErrorCode;
import com.booktalk.common.websocket.StompRejectedException;
import java.security.Principal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

/**
 * STOMP 인증·인가 (개발_적용_가이드.md 8장, api-spec.md 4.2). STOMP 프레임은 HTTP 필터를 지나지 않으므로 여기서 한다.
 * <ul>
 *   <li>CONNECT: Authorization: Bearer 토큰 검증. 없거나 틀리면 거부(익명 연결 없음).</li>
 *   <li>SUBSCRIBE: /topic/rooms/{id}는 그 방에 참여 중인 사람만, 그 밖에는 /user/queue/errors만 허용.</li>
 *   <li>SEND: /app/** 만 허용. 클라이언트가 /topic이나 /user로 직접 보내 서버 확인 없이 퍼뜨리는 것을 막는다.</li>
 * </ul>
 * 거부하면 StompRejectedException을 던진다. StompErrorHandler가 ERROR 프레임(message 헤더 = 오류 코드)을 보낸다.
 * 허용 목록은 앞부분이 아니라 주소 전체로 비교한다(예: /queue/errors-user{다른 세션}을 직접 구독하지 못하게).
 */
@Component
@RequiredArgsConstructor
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    static final String ERROR_QUEUE = "/user/queue/errors";
    private static final Pattern ROOM_TOPIC = Pattern.compile("^/topic/rooms/(\\d{1,18})$");
    private static final String APP_PREFIX = "/app/";
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenProvider tokenProvider;
    private final ChatRoomService chatRoomService;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        // wrap()으로 만든 복사본에 setUser를 하면 세션에 반영되지 않는다. 메시지에 붙은 accessor를 그대로 쓴다.
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) {
            return message;
        }
        if (accessor.getMessageType() == SimpMessageType.CONNECT) {   // CONNECT·STOMP 명령 모두
            accessor.setUser(authenticate(accessor));
        } else if (accessor.getCommand() == StompCommand.SUBSCRIBE) {
            checkSubscribe(accessor);
        } else if (accessor.getCommand() == StompCommand.SEND) {
            checkSend(accessor);
        }
        return message;
    }

    private StompPrincipal authenticate(StompHeaderAccessor accessor) {
        String header = accessor.getFirstNativeHeader("Authorization");
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            throw reject(ErrorCode.LOGIN_REQUIRED);
        }
        return tokenProvider.parse(header.substring(BEARER_PREFIX.length()))
                .map(member -> new StompPrincipal(member.memberId()))
                .orElseThrow(() -> reject(ErrorCode.LOGIN_REQUIRED));
    }

    private void checkSubscribe(StompHeaderAccessor accessor) {
        Long memberId = memberId(accessor);
        String destination = String.valueOf(accessor.getDestination());
        if (ERROR_QUEUE.equals(destination)) {
            return;
        }
        Matcher room = ROOM_TOPIC.matcher(destination);
        if (!room.matches()) {
            throw reject(ErrorCode.FORBIDDEN);
        }
        if (!chatRoomService.isActiveParticipant(Long.valueOf(room.group(1)), memberId)) {
            throw reject(ErrorCode.NOT_PARTICIPANT);
        }
    }

    private void checkSend(StompHeaderAccessor accessor) {
        memberId(accessor);
        String destination = accessor.getDestination();
        if (destination == null || !destination.startsWith(APP_PREFIX)) {
            throw reject(ErrorCode.FORBIDDEN);
        }
    }

    private static Long memberId(StompHeaderAccessor accessor) {
        Principal user = accessor.getUser();
        if (user instanceof StompPrincipal principal) {
            return principal.memberId();
        }
        throw reject(ErrorCode.LOGIN_REQUIRED);
    }

    private static StompRejectedException reject(ErrorCode code) {
        return new StompRejectedException(code);
    }
}
