package com.booktalk.library.entity;

import com.booktalk.common.entity.BaseTimeEntity;
import com.booktalk.member.entity.Member;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** bookshelf 테이블 (db-design.md 4장). 회원당 1개, 가입 때 만든다. */
@Getter
@Entity
@Table(name = "bookshelf")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Bookshelf extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, unique = true)
    private Member member;

    /** 기본 비공개 */
    @Column(name = "is_public", nullable = false)
    private boolean publicShelf;

    @Column(name = "book_count", nullable = false)
    private int bookCount;

    @Column(name = "like_count", nullable = false)
    private int likeCount;

    /** 꾸미기 단순 설정(후순위). 값 형식 미확정 */
    @Column(length = 50)
    private String theme;

    /** 지금까지의 최고 읽은 권수. 성장 단계가 내려가지 않게 이 값으로 계산(prd.md 4.4) */
    @Column(name = "max_read_count", nullable = false)
    private int maxReadCount;

    private Bookshelf(Member member) {
        this.member = member;
        this.publicShelf = false;
        this.bookCount = 0;
        this.likeCount = 0;
        this.maxReadCount = 0;
    }

    /** 가입할 때 빈 서재를 만든다. */
    public static Bookshelf createFor(Member member) {
        return new Bookshelf(member);
    }

    /** 책을 담았을 때 담은 책 수를 맞춘다(db-design.md 7장). */
    /** 공개 설정(api-spec.md 5.1 PATCH /api/shelves/me) */
    public void changeVisibility(boolean publicShelf) {
        this.publicShelf = publicShelf;
    }

    public void addBook() {
        this.bookCount++;
    }

    public void removeBook() {
        this.bookCount--;
    }

    /** 지금 읽은 권수가 최고 기록을 넘으면 갱신한다. 줄어도 내려가지 않는다. */
    public void recordReadCount(int readCount) {
        this.maxReadCount = Math.max(this.maxReadCount, readCount);
    }
}
