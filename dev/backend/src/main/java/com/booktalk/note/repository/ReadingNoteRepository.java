package com.booktalk.note.repository;

import com.booktalk.note.entity.ReadingNote;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReadingNoteRepository extends JpaRepository<ReadingNote, Long> {

    /**
     * 내 노트 최신순. workId가 null이면 전체(독서 노트 탭), 있으면 그 작품만(책 패널).
     * 작품·출처 대화방을 함께 읽어 목록에서 줄마다 쿼리가 나가지 않게 한다.
     * 정렬 인덱스는 (member_id, work_id, created_at)이다.
     */
    @Query("""
            select n from ReadingNote n
            join fetch n.work
            left join fetch n.sourceRoom
            where n.member.id = :memberId and (:workId is null or n.work.id = :workId)
            order by n.createdAt desc, n.id desc
            """)
    Slice<ReadingNote> findMine(@Param("memberId") Long memberId, @Param("workId") Long workId, Pageable pageable);
}
