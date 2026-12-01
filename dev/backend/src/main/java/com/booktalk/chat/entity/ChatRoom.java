package com.booktalk.chat.entity;

import com.booktalk.book.entity.Edition;
import com.booktalk.book.entity.Work;
import com.booktalk.common.entity.BaseTimeEntity;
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
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * chat_room 테이블 (db-design.md 4장). 방은 작품에 속하고, 카드 표지는 개설 때 고른 판본이다.
 * 방장 위임·종료처럼 함께 바뀌어야 하는 값은 메서드 하나로만 바꾼다(개발_적용_가이드.md 2장 ⑧).
 */
@Getter
@Entity
@Table(name = "chat_room")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatRoom extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "work_id", nullable = false)
    private Work work;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "edition_id", nullable = false)
    private Edition edition;

    /** 개설자. 바뀌지 않는다. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "creator_id", nullable = false)
    private Member creator;

    /** 현재 방장. 아무도 없이 종료되면 null. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id")
    private Member owner;

    @Column(nullable = false, length = 50)
    private String title;

    @Column(name = "max_members", nullable = false)
    private int maxMembers;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RoomStatus status;

    /** 최근 일반(TALK) 메시지 시각. 시스템 메시지는 바꾸지 않는다. */
    @Column(name = "last_message_at")
    private LocalDateTime lastMessageAt;

    private ChatRoom(Edition edition, Member creator, String title, int maxMembers) {
        this.work = edition.getWork();
        this.edition = edition;
        this.creator = creator;
        this.owner = creator;
        this.title = title;
        this.maxMembers = maxMembers;
        this.status = RoomStatus.OPEN;
    }

    /** 개설. 만든 사람이 방장이다(prd.md 4.3). edition은 작품을 함께 읽어 둔 것이어야 한다. */
    public static ChatRoom open(Edition edition, Member creator, String title, int maxMembers) {
        return new ChatRoom(edition, creator, title, maxMembers);
    }

    public boolean isOpen() {
        return status == RoomStatus.OPEN;
    }

    /** 프록시를 초기화하지 않고 방장 id만 비교한다. */
    public boolean isOwnedBy(Long memberId) {
        return owner != null && memberId != null && owner.getId().equals(memberId);
    }

    /** 방장이 나가 남은 참여자 중 가장 먼저 들어온 사람에게 넘긴다(prd.md 4.3). */
    public void changeOwner(Member newOwner) {
        this.owner = newOwner;
    }

    /** 일반 메시지가 저장됨. 내 대화방 정렬·인기 동률 정렬에 쓴다. */
    public void recordTalk(LocalDateTime sentAt) {
        this.lastMessageAt = sentAt;
    }

    /** 방장의 방 설정 변경. null인 값은 그대로 둔다. 최대 인원 ≥ 참여자 수 검증은 서비스가 한다. */
    public void changeSettings(String newTitle, Integer newMaxMembers) {
        if (newTitle != null) {
            this.title = newTitle;
        }
        if (newMaxMembers != null) {
            this.maxMembers = newMaxMembers;
        }
    }

    /** 방장이 종료한다. 참여자는 그대로 남아 지난 메시지를 읽는다(prd.md 4.3). */
    public void endByOwner() {
        this.status = RoomStatus.ENDED;
    }

    /** 남은 참여자가 없어 종료한다. 방장도 비운다. */
    public void endBecauseEmpty() {
        this.status = RoomStatus.ENDED;
        this.owner = null;
    }

    /** 관리자 폐쇄 (prd.md 4.8). 종료된 방도 폐쇄로 바꿀 수 있다. 참여자는 남아 지난 메시지를 읽는다. */
    public void closeByAdmin() {
        this.status = RoomStatus.CLOSED;
    }

    public boolean isClosed() {
        return status == RoomStatus.CLOSED;
    }
}
