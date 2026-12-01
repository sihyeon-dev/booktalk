package com.booktalk.library.entity;

import com.booktalk.common.entity.BaseCreatedEntity;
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
 * guestbook 테이블 (db-design.md 4장). 고치기는 없고, 지우면 행을 실제로 지운다
 * (작성자·서재 주인·관리자, db-design.md 1장 삭제 원칙).
 */
@Getter
@Entity
@Table(name = "guestbook")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Guestbook extends BaseCreatedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bookshelf_id", nullable = false, updatable = false)
    private Bookshelf bookshelf;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "writer_id", nullable = false, updatable = false)
    private Member writer;

    @Column(nullable = false, length = 300, updatable = false)
    private String content;

    private Guestbook(Bookshelf bookshelf, Member writer, String content) {
        this.bookshelf = bookshelf;
        this.writer = writer;
        this.content = content;
    }

    public static Guestbook write(Bookshelf bookshelf, Member writer, String content) {
        return new Guestbook(bookshelf, writer, content);
    }
}
