package com.booktalk.chat.entity;

import com.booktalk.member.entity.Member;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * chat_participant 테이블 (db-design.md 4장). 회원과 방 한 쌍에 한 줄만 둔다.
 * left_at이 비어 있으면 참여 중이다. 나갔다가 다시 들어오면 같은 줄을 다시 쓴다.
 */
@Getter
@Entity
@Table(name = "chat_participant")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatParticipant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private ChatRoom room;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    /** 마지막 입장 시각. 방장 위임 순서 기준. */
    @Column(name = "joined_at", nullable = false)
    private LocalDateTime joinedAt;

    @Column(name = "left_at")
    private LocalDateTime leftAt;

    private ChatParticipant(ChatRoom room, Member member, LocalDateTime joinedAt) {
        this.room = room;
        this.member = member;
        this.joinedAt = joinedAt;
    }

    public static ChatParticipant join(ChatRoom room, Member member, LocalDateTime now) {
        return new ChatParticipant(room, member, now);
    }

    public boolean isActive() {
        return leftAt == null;
    }

    /** 나갔던 방에 다시 들어옴. 입장 시각을 새로 써서 방장 위임 순서에서도 맨 뒤가 된다. */
    public void rejoin(LocalDateTime now) {
        this.joinedAt = now;
        this.leftAt = null;
    }

    public void leave(LocalDateTime now) {
        this.leftAt = now;
    }
}
