package com.booktalk.chat.entity;

import com.booktalk.common.entity.BaseCreatedEntity;
import com.booktalk.member.entity.Member;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** chat_message 테이블 (db-design.md 4장). 시스템 메시지는 보낸 사람이 없다. */
@Getter
@Entity
@Table(name = "chat_message")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatMessage extends BaseCreatedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private ChatRoom room;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sender_id")
    private Member sender;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MessageType type;

    @Column(nullable = false, length = 1000)
    private String content;

    private ChatMessage(ChatRoom room, Member sender, MessageType type, String content) {
        this.room = room;
        this.sender = sender;
        this.type = type;
        this.content = content;
    }

    /** 참여자가 보낸 일반 메시지. 카드의 메시지 수·최근 메시지, 인기 정렬은 이것만 센다. */
    public static ChatMessage talk(ChatRoom room, Member sender, String content) {
        return new ChatMessage(room, sender, MessageType.TALK, content);
    }

    /** 개설·입장·나가기·방장 위임 같은 사건 알림 (api-spec.md 4.1). 방의 last_message_at은 바꾸지 않는다. */
    public static ChatMessage system(ChatRoom room, String content) {
        return new ChatMessage(room, null, MessageType.SYSTEM, content);
    }
}
