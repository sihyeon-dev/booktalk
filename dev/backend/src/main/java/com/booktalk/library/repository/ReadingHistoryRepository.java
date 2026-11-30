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
}
