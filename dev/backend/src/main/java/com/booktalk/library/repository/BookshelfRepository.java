package com.booktalk.library.repository;

import com.booktalk.library.entity.Bookshelf;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookshelfRepository extends JpaRepository<Bookshelf, Long> {

    Optional<Bookshelf> findByMemberId(Long memberId);
}
