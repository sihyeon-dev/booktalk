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

    /**
     * 서재 탐색 카드의 책등 미리보기: 서재마다 최근 담은 책 limit권(새로 담은 것부터).
     * 카드 20장을 한 번에 채우려고 서재별로 순번을 매기는 창 함수(MySQL 8)를 쓴다.
     * 서재마다 따로 부르면(N+1) 카드 수만큼 쿼리가 나간다.
     */
    @Query(value = """
            select t.bookshelf_id as shelfId, t.title as title, t.spine_color as spineColor
            from (
                select sb.bookshelf_id, e.title, sb.spine_color, sb.id,
                       row_number() over (partition by sb.bookshelf_id order by sb.id desc) as rn
                from shelf_book sb join edition e on e.id = sb.edition_id
                where sb.bookshelf_id in (:shelfIds)
            ) t
            where t.rn <= :limit
            order by t.bookshelf_id, t.id desc
            """, nativeQuery = true)
    List<SpineRow> findRecentSpines(@Param("shelfIds") Collection<Long> shelfIds, @Param("limit") int limit);

    /** findRecentSpines 한 줄 */
    interface SpineRow {
        Long getShelfId();

        String getTitle();

        String getSpineColor();
    }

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
