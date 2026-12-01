package com.booktalk.chat.dto;

import com.booktalk.chat.entity.ChatMessage;
import com.booktalk.chat.entity.MessageType;
import com.booktalk.member.entity.Member;
import java.time.LocalDateTime;

/** 메시지 한 건 (api-spec.md 4.1). 시스템 메시지는 sender가 null. REST 조회와 STOMP 발행이 같은 모양을 쓴다. */
public record ChatMessageResponse(Long messageId, MessageType type, Sender sender, String content,
                                  LocalDateTime createdAt) {

    public record Sender(Long memberId, String nickname) {
    }

    public static ChatMessageResponse from(ChatMessage message) {
        Member sender = message.getSender();
        return new ChatMessageResponse(message.getId(), message.getType(),
                sender == null ? null : new Sender(sender.getId(), sender.getNickname()),
                message.getContent(), message.getCreatedAt());
    }
}
