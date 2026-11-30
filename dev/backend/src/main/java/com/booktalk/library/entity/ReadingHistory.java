package com.booktalk.library.entity;

import com.booktalk.common.entity.BaseCreatedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

/**
 * reading_history 테이블 (db-design.md 4장). 완독 한 번에 한 줄.
 * 서재에서 책을 빼면 DB의 ON DELETE CASCADE로 함께 지워진다.
 */
@Getter
@Entity
@Table(name = "reading_history")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReadingHistory extends BaseCreatedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shelf_book_id", nullable = false)
    private ShelfBook shelfBook;

    /** 몇 번째 완독인지 */
    @Column(name = "round", nullable = false)
    private int round;

    @Column(name = "finished_date", nullable = false)
    private LocalDate finishedDate;

    private ReadingHistory(ShelfBook shelfBook, int round, LocalDate finishedDate) {
        this.shelfBook = shelfBook;
        this.round = round;
        this.finishedDate = finishedDate;
    }

    static ReadingHistory of(ShelfBook shelfBook, int round, LocalDate finishedDate) {
        return new ReadingHistory(shelfBook, round, finishedDate);
    }
}
