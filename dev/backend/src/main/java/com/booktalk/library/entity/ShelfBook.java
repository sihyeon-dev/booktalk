package com.booktalk.library.entity;

import com.booktalk.book.entity.Edition;
import com.booktalk.common.entity.BaseTimeEntity;
import com.booktalk.library.support.SpineColor;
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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** shelf_book 테이블 (db-design.md 4장). 서재에 담은 판본 한 권. 같은 판본은 한 서재에 한 번만. */
@Getter
@Entity
@Table(name = "shelf_book")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ShelfBook extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bookshelf_id", nullable = false)
    private Bookshelf bookshelf;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "edition_id", nullable = false)
    private Edition edition;

    @Enumerated(EnumType.STRING)
    @Column(name = "read_status", nullable = false, length = 20)
    private ReadStatus readStatus;

    /** 회독 수. 1 이상이면 "읽은 책" */
    @Column(name = "read_count", nullable = false)
    private int readCount;

    private LocalDate lastFinishedDate;

    /** 책장에 꽂힌 순서. 작을수록 앞 */
    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(length = 100)
    private String oneLineReview;

    @Column(name = "spine_color", nullable = false, length = 7)
    private String spineColor;

    @Enumerated(EnumType.STRING)
    @Column(name = "cover_source", nullable = false, length = 20)
    private CoverSource coverSource;

    @Column(length = 500)
    private String coverUrl;

    private ShelfBook(Bookshelf bookshelf, Edition edition, int sortOrder) {
        this.bookshelf = bookshelf;
        this.edition = edition;
        this.sortOrder = sortOrder;
        this.readStatus = ReadStatus.BEFORE;
        this.readCount = 0;
        this.spineColor = SpineColor.of(edition);
    }

    /** 책장에 새로 꽂는다. 읽기 전 상태로 시작한다. */
    public static ShelfBook place(Bookshelf bookshelf, Edition edition, int sortOrder, CoverSource coverSource) {
        ShelfBook shelfBook = new ShelfBook(bookshelf, edition, sortOrder);
        shelfBook.changeCover(coverSource);
        return shelfBook;
    }

    /**
     * 카카오 표지 또는 기본 표지. 판본에 카카오 표지가 없으면 기본 표지(NONE)가 된다.
     * 올린 표지에서 바꾸는 경우를 위해 책등 색도 판본의 팔레트 색으로 되돌린다(SpineColor).
     */
    public void changeCover(CoverSource source) {
        this.spineColor = SpineColor.of(edition);
        if (source == CoverSource.KAKAO && edition.getThumbnailUrl() != null) {
            this.coverSource = CoverSource.KAKAO;
            this.coverUrl = edition.getThumbnailUrl();
        } else {
            this.coverSource = CoverSource.NONE;
            this.coverUrl = null;
        }
    }

    /**
     * 직접 올린 표지로 바꾼다. url은 FileStorage가 돌려준 주소(/files/covers/...).
     * coverColor는 그 이미지에서 뽑은 대표 색(CoverColor, "#RRGGBB")이고 책등 색이 된다(shelf-3d.md 5.2).
     * 이미지에서 색을 뽑지 못했으면(null) 판본의 팔레트 색을 쓴다.
     */
    public void useUploadedCover(String url, String coverColor) {
        this.coverSource = CoverSource.UPLOAD;
        this.coverUrl = url;
        this.spineColor = coverColor != null ? coverColor : SpineColor.of(edition);
    }

    /** 지금 표지가 직접 올린 것이면 그 파일 주소, 아니면 null. 표지를 바꾸거나 책을 뺄 때 지울 파일을 고른다. */
    public String uploadedCoverUrl() {
        return coverSource == CoverSource.UPLOAD ? coverUrl : null;
    }

    /** 읽기 전·읽는 중으로 바꾼다. 지난 완독 기록(회독 수·최근 완독일)은 남는다. 완독은 finishReading으로만. */
    public void changeStatus(ReadStatus status) {
        if (status == ReadStatus.DONE) {
            throw new IllegalArgumentException("완독은 finishReading으로 처리합니다.");
        }
        this.readStatus = status;
    }

    /** 완독 1회: 상태·회독 수·최근 완독일을 함께 바꾸고, 저장할 완독 이력을 돌려준다. */
    public ReadingHistory finishReading(LocalDate finishedDate) {
        this.readStatus = ReadStatus.DONE;
        this.readCount++;
        this.lastFinishedDate = finishedDate;
        return ReadingHistory.of(this, readCount, finishedDate);
    }

    /** 앞뒤 공백을 빼고 저장한다. 빈 문자열이면 한줄평을 지운다. */
    public void writeReview(String review) {
        String value = review == null ? "" : review.strip();
        this.oneLineReview = value.isEmpty() ? null : value;
    }

    public void moveTo(int sortOrder) {
        this.sortOrder = sortOrder;
    }
}
