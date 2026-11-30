package com.booktalk.library.repository;

import com.booktalk.library.entity.Bookshelf;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookshelfRepository extends JpaRepository<Bookshelf, Long> {

    Optional<Bookshelf> findByMemberId(Long memberId);

    /**
     * 내 서재 행을 잠그고 읽는다(SELECT ... FOR UPDATE). 서재를 바꾸는 트랜잭션은 이것을 가장 먼저 부른다.
     * 같은 서재의 변경이 한 줄로 서서 책 수·순서·회독 수가 어긋나지 않는다(개발_적용_가이드.md 6장).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Bookshelf b where b.member.id = :memberId")
    Optional<Bookshelf> findByMemberIdForUpdate(@Param("memberId") Long memberId);

    /** 서재 책만 바뀐 경우에도 서재의 갱신 시각(서재 탐색 정렬)을 올린다. 쌓인 변경을 먼저 반영한 뒤 실행한다. */
    @Modifying(flushAutomatically = true)
    @Query("update Bookshelf b set b.updatedAt = :now where b.id = :id")
    void touch(@Param("id") Long id, @Param("now") LocalDateTime now);
}
