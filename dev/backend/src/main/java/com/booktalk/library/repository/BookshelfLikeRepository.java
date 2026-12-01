package com.booktalk.library.repository;

import com.booktalk.library.entity.BookshelfLike;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookshelfLikeRepository extends JpaRepository<BookshelfLike, Long> {

    boolean existsByBookshelfIdAndMemberId(Long bookshelfId, Long memberId);

    /**
     * 좋아요 취소. 지운 행 수(0 또는 1)를 돌려준다. 같은 취소가 동시에 와도 1을 받는 쪽은 하나뿐이라
     * 그쪽만 좋아요 수를 내린다.
     */
    @Modifying
    @Query("delete from BookshelfLike l where l.bookshelf.id = :shelfId and l.member.id = :memberId")
    int deleteByShelfAndMember(@Param("shelfId") Long shelfId, @Param("memberId") Long memberId);
}
