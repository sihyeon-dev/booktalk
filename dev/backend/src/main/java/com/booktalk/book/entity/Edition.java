package com.booktalk.book.entity;

import com.booktalk.book.client.BookInfo;
import com.booktalk.common.entity.BaseCreatedEntity;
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
import java.time.LocalDate;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * edition 테이블 (db-design.md 4장). ISBN13 하나 = 판본 하나. 서재에는 판본을 담는다.
 * 책을 고른 시점(대화방 개설·서재 담기·추천글)에 카카오 값으로 한 번 저장하고 이후 바꾸지 않는다.
 * 사진으로 등록한 책(source = PHOTO)은 ISBN13이 없고, 회원이 쓴 제목·저자만 있다(shelf-3d.md 5.2).
 */
@Getter
@Entity
@Table(name = "edition")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Edition extends BaseCreatedEntity {

    static final String NAME_SEPARATOR = ", ";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "work_id", nullable = false)
    private Work work;

    /** 사진으로 등록한 책은 null */
    @Column(length = 13, columnDefinition = "CHAR(13)")
    private String isbn13;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private EditionSource source;

    @Column(nullable = false)
    private String title;

    /** 여러 명은 ", "로 이어 저장 */
    @Column(length = 500)
    private String authors;

    @Column(length = 500)
    private String translators;

    @Column(length = 100)
    private String publisher;

    private LocalDate publishedDate;

    @Column(length = 500)
    private String thumbnailUrl;

    @Column(length = 1000)
    private String description;

    private Integer price;

    private Integer salePrice;

    private Edition(Work work, BookInfo info) {
        this.work = work;
        this.isbn13 = info.isbn13();
        this.source = EditionSource.KAKAO;
        this.title = cut(info.title(), 255);
        this.authors = cut(join(info.authors()), 500);
        this.translators = cut(join(info.translators()), 500);
        this.publisher = cut(info.publisher(), 100);
        this.publishedDate = info.publishedDate();
        // URL은 잘리면 쓸 수 없으므로 칼럼보다 길면 비워 기본 표지를 쓰게 한다(prd.md 4.2).
        this.thumbnailUrl = info.thumbnailUrl() != null && info.thumbnailUrl().length() <= 500
                ? info.thumbnailUrl() : null;
        this.description = cut(info.description(), 1000);
        this.price = info.price();
        this.salePrice = info.salePrice();
    }

    /** info.isbn13()은 유효한 값이어야 한다(BookService가 확인). */
    public static Edition create(Work work, BookInfo info) {
        return new Edition(work, info);
    }

    private Edition(Work work, String title, String author) {
        this.work = work;
        this.source = EditionSource.PHOTO;
        this.title = cut(title, 255);
        this.authors = cut(author, 500);
    }

    /** 사진으로 등록한 책의 판본. 제목·저자는 회원이 쓴 값이고 표지는 서재 책의 업로드 표지다. */
    public static Edition photo(Work work, String title, String author) {
        return new Edition(work, title, author);
    }

    public boolean isPhoto() {
        return source == EditionSource.PHOTO;
    }

    /** 사진 책의 저자는 회원이 쓴 글 그대로 한 명으로 본다(쉼표로 나누지 않음) */
    public List<String> authorList() {
        if (isPhoto()) {
            return authors == null || authors.isEmpty() ? List.of() : List.of(authors);
        }
        return split(authors);
    }

    public List<String> translatorList() {
        return split(translators);
    }

    private static String join(List<String> names) {
        return names.isEmpty() ? null : String.join(NAME_SEPARATOR, names);
    }

    private static List<String> split(String names) {
        return names == null || names.isEmpty() ? List.of() : List.of(names.split(NAME_SEPARATOR));
    }

    static String cut(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
