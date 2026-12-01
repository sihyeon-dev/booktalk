package com.booktalk.library.repository;

import com.booktalk.library.entity.Guestbook;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GuestbookRepository extends JpaRepository<Guestbook, Long> {

    /**
     * 방명록 한 페이지, 최신순(같은 시각이면 id 큰 것부터). 작성자 닉네임을 함께 읽는다.
     * 인덱스 idx_guestbook_shelf_created (bookshelf_id, created_at)를 쓴다.
     */
    @Query(value = """
            select g from Guestbook g join fetch g.writer
            where g.bookshelf.id = :shelfId
            order by g.createdAt desc, g.id desc
            """,
            countQuery = "select count(g) from Guestbook g where g.bookshelf.id = :shelfId")
    Page<Guestbook> findPageByShelf(@Param("shelfId") Long shelfId, Pageable pageable);

    /** 삭제 권한 확인용: 서재 주인 id까지 함께 읽는다. */
    @Query("select g from Guestbook g join fetch g.bookshelf b join fetch b.member where g.id = :id")
    Optional<Guestbook> findWithShelfById(@Param("id") Long id);
}
