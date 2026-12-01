package com.booktalk.note.entity;

import com.booktalk.book.entity.Work;
import com.booktalk.chat.entity.ChatRoom;
import com.booktalk.common.entity.BaseTimeEntity;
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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * reading_note 테이블 (db-design.md 8장). 판본이 아니라 작품에 붙어, 판본을 바꿔 다시 읽어도 노트가 이어진다.
 * 작성자·작품·출처 대화방은 쓴 뒤 바뀌지 않는다(updatable = false). 삭제 표시 칼럼이 없어 지우면 행을 지운다.
 */
@Getter
@Entity
@Table(name = "reading_note")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReadingNote extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, updatable = false)
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "work_id", nullable = false, updatable = false)
    private Work work;

    /** 쪽수 (예: "12", "12~15"). 없으면 null */
    @Column(length = 20)
    private String page;

    /** 구절. 없으면 null */
    @Column(length = 1000)
    private String quote;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String thought;

    /** 대화방 빠른 메모로 저장했을 때 그 방. 책 패널에서 쓴 노트는 null */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_room_id", updatable = false)
    private ChatRoom sourceRoom;

    private ReadingNote(Member member, Work work, ChatRoom sourceRoom, String page, String quote, String thought) {
        this.member = member;
        this.work = work;
        this.sourceRoom = sourceRoom;
        edit(page, quote, thought);
    }

    /** sourceRoom은 빠른 메모일 때만, 아니면 null. */
    public static ReadingNote write(Member member, Work work, ChatRoom sourceRoom,
                                    String page, String quote, String thought) {
        return new ReadingNote(member, work, sourceRoom, page, quote, thought);
    }

    public void edit(String page, String quote, String thought) {
        this.page = page;
        this.quote = quote;
        this.thought = thought;
    }

    public boolean isWrittenBy(Long memberId) {
        return member.getId().equals(memberId);
    }
}
