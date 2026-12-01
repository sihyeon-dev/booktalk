package com.booktalk.note.repository;

import com.booktalk.note.entity.RereadGuide;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RereadGuideRepository extends JpaRepository<RereadGuide, Long> {

    Optional<RereadGuide> findByMemberIdAndWorkId(Long memberId, Long workId);

    /**
     * AI에 보낼 책소개: 이 작품의 판본 중 소개가 있는 것을 먼저 저장된 순서로.
     * 판본 조회는 book 패키지 저장소가 아니라 여기 둔다(book 패키지는 고치지 않음, 읽기 전용 조회 하나뿐).
     */
    @Query("""
            select e.description from Edition e
            where e.work.id = :workId and e.description is not null and e.description <> ''
            order by e.id
            """)
    List<String> findDescriptions(@Param("workId") Long workId, Pageable pageable);
}
