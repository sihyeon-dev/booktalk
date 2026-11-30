package com.booktalk.book.repository;

import com.booktalk.book.entity.Edition;
import java.util.Optional;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;

public interface EditionRepository extends JpaRepository<Edition, Long> {

    /** 작품까지 함께 읽는다. 판본을 다른 트랜잭션으로 넘겨도 작품 값을 쓸 수 있게 한다. */
    @Query("select e from Edition e join fetch e.work where e.isbn13 = :isbn13")
    Optional<Edition> findWithWorkByIsbn13(@Param("isbn13") String isbn13);
}
