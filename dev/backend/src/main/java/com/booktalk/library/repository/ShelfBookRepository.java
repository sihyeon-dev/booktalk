package com.booktalk.library.repository;

import com.booktalk.library.entity.ShelfBook;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShelfBookRepository extends JpaRepository<ShelfBook, Long> {

    /** 책장 목록(꽂힌 순서). 응답에 쓸 판본·작품을 함께 읽는다. */
    @Query("""
            select sb from ShelfBook sb join fetch sb.edition e join fetch e.work
            where sb.bookshelf.id = :shelfId
            order by sb.sortOrder, sb.id
            """)
    List<ShelfBook> findShelf(@Param("shelfId") Long shelfId);

    @Query("select sb from ShelfBook sb join fetch sb.edition e join fetch e.work where sb.id = :id")
    Optional<ShelfBook> findWithBookById(@Param("id") Long id);

    boolean existsByBookshelfIdAndEditionId(Long bookshelfId, Long editionId);

    @Query("select coalesce(max(sb.sortOrder), 0) from ShelfBook sb where sb.bookshelf.id = :shelfId")
    int findMaxSortOrder(@Param("shelfId") Long shelfId);

    /** 회독 수가 minReadCount 이상인 책 수. 읽은 권수는 1을 넣는다(db-design.md 6장). */
    long countByBookshelfIdAndReadCountGreaterThanEqual(Long bookshelfId, int minReadCount);

    /** 받은 ISBN13 가운데 이 회원의 서재에 담긴 것 (책 검색·상세의 inMyShelf) */
    @Query("""
            select sb.edition.isbn13 from ShelfBook sb
            where sb.bookshelf.member.id = :memberId and sb.edition.isbn13 in :isbns
            """)
    Set<String> findShelvedIsbns(@Param("memberId") Long memberId, @Param("isbns") Collection<String> isbns);

    /** 그 작품(어느 판본이든)을 한 번 이상 완독한 회원 수 (db-design.md 6장 "읽은 회원 수") */
    @Query("""
            select count(distinct sb.bookshelf.id) from ShelfBook sb
            where sb.edition.work.id = :workId and sb.readCount >= 1
            """)
    long countReadersByWorkId(@Param("workId") Long workId);
}
