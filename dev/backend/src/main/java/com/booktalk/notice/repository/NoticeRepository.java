package com.booktalk.notice.repository;

import com.booktalk.notice.entity.Notice;
import com.booktalk.notice.entity.NoticeDisplay;
import java.util.Collection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NoticeRepository extends JpaRepository<Notice, Long> {

    /** 노출 위치별 최신순. 인덱스 idx_notice_display_created (display, created_at)를 탄다. */
    @Query(value = """
            select n from Notice n
            where n.display in :displays
            order by n.createdAt desc, n.id desc
            """,
            countQuery = "select count(n) from Notice n where n.display in :displays")
    Page<Notice> findShown(@Param("displays") Collection<NoticeDisplay> displays, Pageable pageable);
}
