package com.booktalk.chat.websocket;

import com.booktalk.chat.service.ChatMessageCreatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 저장된 메시지를 커밋이 끝난 뒤 방 구독자에게 보낸다(architecture.md 3.2).
 * 롤백되면 불리지 않으므로 저장되지 않은 메시지가 퍼지지 않는다. 보내기 실패는 메시지 저장을 되돌리지 않고 로그만 남긴다
 * (이미 커밋됨. 화면은 다시 들어오거나 이어 불러오기로 맞춰진다).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChatMessageBroadcaster {

    private static final String ROOM_TOPIC = "/topic/rooms/";

    private final SimpMessagingTemplate messagingTemplate;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void broadcast(ChatMessageCreatedEvent event) {
        try {
            messagingTemplate.convertAndSend(ROOM_TOPIC + event.roomId(),
                    RoomMessagePayload.of(event.message(), event.event()));
        } catch (MessagingException e) {
            log.warn("대화방 메시지 발행 실패 roomId={} messageId={}", event.roomId(), event.message().messageId(), e);
        }
    }
}
