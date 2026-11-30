package com.booktalk.book.repository;

import com.booktalk.book.entity.Work;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkRepository extends JpaRepository<Work, Long> {

    Optional<Work> findByWorkKey(String workKey);
}
