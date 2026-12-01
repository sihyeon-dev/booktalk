package com.booktalk.chat.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

/** chat_room_tag 테이블 (db-design.md 4장). `#` 없이 저장하고, 방마다 최대 3개는 서비스가 검사한다. */
@Getter
@Entity
@Table(name = "chat_room_tag")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatRoomTag {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private ChatRoom room;

    @Column(nullable = false, length = 20)
    private String name;

    private ChatRoomTag(ChatRoom room, String name) {
        this.room = room;
        this.name = name;
    }

    public static ChatRoomTag of(ChatRoom room, String name) {
        return new ChatRoomTag(room, name);
    }
}
