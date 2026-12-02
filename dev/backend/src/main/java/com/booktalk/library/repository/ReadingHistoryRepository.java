package com.booktalk.library.repository;

import com.booktalk.library.entity.ReadingHistory;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReadingHistoryRepository extends JpaRepository<ReadingHistory, Long> {

    /** 그 서재에서 기간 안(양끝 포함)에 쌓인 완독 이력 수 (db-design.md 6장 "이번 달 완독") */
    @Query("""
            select count(h) from ReadingHistory h
            where h.shelfBook.bookshelf.id = :shelfId and h.finishedDate between :from and :to
            """)
    long countFinished(@Param("shelfId") Long shelfId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    List<ReadingHistory> findByShelfBookIdOrderByRound(Long shelfBookId);

    /**
     * 독서 통계용: 그 서재에서 기간 안(양끝 포함)에 쌓인 완독 이력 한 건마다 한 줄 (api-spec.md 5.1 통계).
     * finished_date 인덱스로 기간을 좁히고, 집계는 서비스가 한다(한 해 이력은 많아야 수백 건).
     */
    @Query("""
            select h.finishedDate as finishedDate, h.round as round, sb.id as shelfBookId, e.authors as authors
            from ReadingHistory h join h.shelfBook sb join sb.edition e
            where sb.bookshelf.id = :shelfId and h.finishedDate between :from and :to
            """)
    List<StatsRow> findStatsRows(@Param("shelfId") Long shelfId, @Param("from") LocalDate from,
                                 @Param("to") LocalDate to);

    /** 그 서재의 가장 이른 완독일(없으면 null). 통계 화면의 연도 고르기 범위 */
    @Query("select min(h.finishedDate) from ReadingHistory h where h.shelfBook.bookshelf.id = :shelfId")
    LocalDate findFirstFinishedDate(@Param("shelfId") Long shelfId);

    interface StatsRow {
        LocalDate getFinishedDate();

        int getRound();

        Long getShelfBookId();

        /** 판본의 저자들(", "로 이어 붙인 값, 없으면 null) */
        String getAuthors();
    }
}
