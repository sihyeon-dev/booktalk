package com.booktalk.library.repository;

import com.booktalk.library.entity.Bookshelf;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookshelfRepository extends JpaRepository<Bookshelf, Long> {

    Optional<Bookshelf> findByMemberId(Long memberId);

    /** 다른 사람의 서재 정보(api-spec.md 5.2). 주인 닉네임을 함께 읽는다. */
    @Query("select b from Bookshelf b join fetch b.member where b.id = :id")
    Optional<Bookshelf> findWithMemberById(@Param("id") Long id);

    /**
     * 서재 탐색, 최근 갱신순(api-spec.md 5.2): 공개이면서 책이 1권 이상인 서재.
     * 인덱스 idx_bookshelf_explore (is_public, book_count, updated_at)를 쓴다. 같은 시각이면 id가 큰 것부터.
     */
    @Query("""
            select b from Bookshelf b join fetch b.member
            where b.publicShelf = true and b.bookCount >= 1
            order by b.updatedAt desc, b.id desc
            """)
    Slice<Bookshelf> findExploreByRecent(Pageable pageable);

    /** 서재 탐색, 좋아요순. 같으면 최근 갱신순 → id순. */
    @Query("""
            select b from Bookshelf b join fetch b.member
            where b.publicShelf = true and b.bookCount >= 1
            order by b.likeCount desc, b.updatedAt desc, b.id desc
            """)
    Slice<Bookshelf> findExploreByLikes(Pageable pageable);

    /**
     * 내 서재 행을 잠그고 읽는다(SELECT ... FOR UPDATE). 서재를 바꾸는 트랜잭션은 이것을 가장 먼저 부른다.
     * 같은 서재의 변경이 한 줄로 서서 책 수·순서·회독 수가 어긋나지 않는다(개발_적용_가이드.md 6장).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Bookshelf b where b.member.id = :memberId")
    Optional<Bookshelf> findByMemberIdForUpdate(@Param("memberId") Long memberId);

    /**
     * 서재 행을 id로 잠그고 읽는다. 좋아요·취소가 같은 서재에서 한 줄로 서게 한다(ShelfSocialService).
     * 같은 유니크 키를 동시에 넣으면 InnoDB가 교착(deadlock)으로 한쪽을 실패시키므로 그 전에 줄을 세운다.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Bookshelf b where b.id = :id")
    Optional<Bookshelf> findByIdForUpdate(@Param("id") Long id);

    /** 서재 책만 바뀐 경우에도 서재의 갱신 시각(서재 탐색 정렬)을 올린다. 쌓인 변경을 먼저 반영한 뒤 실행한다. */
    @Modifying(flushAutomatically = true)
    @Query("update Bookshelf b set b.updatedAt = :now where b.id = :id")
    void touch(@Param("id") Long id, @Param("now") LocalDateTime now);

    /**
     * 좋아요 수 +1 (api-spec.md 5.2). 행을 읽어 고치지 않고 한 문장으로 올려 동시에 눌러도 빠지지 않는다.
     * 갱신 시각은 올리지 않는다(서재 탐색 "최근 갱신"은 주인이 서재를 바꾼 때만).
     */
    @Modifying(flushAutomatically = true)
    @Query("update Bookshelf b set b.likeCount = b.likeCount + 1 where b.id = :id")
    int increaseLikeCount(@Param("id") Long id);

    /** 좋아요 수 -1. 0 밑으로 내려가지 않는다. */
    @Modifying(flushAutomatically = true)
    @Query("update Bookshelf b set b.likeCount = b.likeCount - 1 where b.id = :id and b.likeCount > 0")
    int decreaseLikeCount(@Param("id") Long id);

    /** 바꾼 뒤의 좋아요 수(영속성 컨텍스트에 남은 옛 값이 아니라 DB 값) */
    @Query("select b.likeCount from Bookshelf b where b.id = :id")
    int findLikeCount(@Param("id") Long id);
}
