package com.booktalk.chat.websocket;

import com.booktalk.chat.dto.ChatMessageResponse;
import com.booktalk.chat.entity.MessageType;
import com.booktalk.chat.service.RoomEvent;
import java.time.LocalDateTime;

/**
 * /topic/rooms/{roomId}로 보내는 한 건 (api-spec.md 4.2). REST 메시지(4.1)와 같은 칸에 event를 더한다.
 * event는 참여자 수·방 상태가 바뀐 시스템 메시지에만 있고, 일반 메시지와 개설 메시지는 null.
 */
public record RoomMessagePayload(Long messageId, MessageType type, ChatMessageResponse.Sender sender,
                                 String content, LocalDateTime createdAt, RoomEvent event) {

    public static RoomMessagePayload of(ChatMessageResponse message, RoomEvent event) {
        return new RoomMessagePayload(message.messageId(), message.type(), message.sender(),
                message.content(), message.createdAt(), event);
    }
}
