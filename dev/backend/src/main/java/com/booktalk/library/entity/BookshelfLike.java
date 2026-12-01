package com.booktalk.library.entity;

import com.booktalk.common.entity.BaseCreatedEntity;
import com.booktalk.member.entity.Member;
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
 * bookshelf_like 테이블 (db-design.md 4장). 1인 1회는 유니크 키 (bookshelf_id, member_id)가 지킨다.
 * 취소하면 행을 실제로 지운다(db-design.md 1장 삭제 원칙).
 */
@Getter
@Entity
@Table(name = "bookshelf_like")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BookshelfLike extends BaseCreatedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bookshelf_id", nullable = false, updatable = false)
    private Bookshelf bookshelf;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, updatable = false)
    private Member member;

    private BookshelfLike(Bookshelf bookshelf, Member member) {
        this.bookshelf = bookshelf;
        this.member = member;
    }

    public static BookshelfLike of(Bookshelf bookshelf, Member member) {
        return new BookshelfLike(bookshelf, member);
    }
}
