package com.booktalk.note.entity;

import com.booktalk.book.entity.Work;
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
 * reread_guide 테이블 (db-design.md 8장). 회원·작품마다 한 줄이고(uk_reread_guide_member_work), 다시 만들면 같은 줄을 덮어쓴다.
 * content는 RereadGuideContent를 JSON으로 바꾼 글이다.
 *
 * <p>created_at은 "마지막으로 만든 시각"이라 덮어쓸 때도 바뀌어야 한다. 그래서 BaseCreatedEntity(@CreatedDate,
 * updatable = false)를 쓰지 않고 직접 채운다.
 */
@Getter
@Entity
@Table(name = "reread_guide")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RereadGuide {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, updatable = false)
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "work_id", nullable = false, updatable = false)
    private Work work;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    private RereadGuide(Member member, Work work, String content, LocalDateTime createdAt) {
        this.member = member;
        this.work = work;
        overwrite(content, createdAt);
    }

    public static RereadGuide create(Member member, Work work, String content, LocalDateTime createdAt) {
        return new RereadGuide(member, work, content, createdAt);
    }

    public void overwrite(String content, LocalDateTime createdAt) {
        this.content = content;
        this.createdAt = createdAt;
    }
}
