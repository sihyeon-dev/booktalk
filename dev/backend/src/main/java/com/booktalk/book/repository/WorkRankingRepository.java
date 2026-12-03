package com.booktalk.book.repository;

import com.booktalk.book.entity.Work;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * "책" 메뉴 첫 화면 목록 (api-spec.md 3장, prd.md 4.2). 읽기 전용 집계 쿼리만 둔다.
 *
 * <p>대화 수·완독 수는 chat·library 테이블을 세지만, 그 패키지의 엔티티·서비스를 가져오지 않고 SQL로만 읽는다.
 * book이 chat·library 코드를 알게 되면 기존 의존 방향(chat·library → book)이 뒤집히기 때문이다.
 * 대표 판본은 그 작품에서 가장 먼저 저장된 판본(edition.id가 가장 작은 것)이다.
 */
public interface WorkRankingRepository extends Repository<Work, Long> {

    /** 작품별 최근 24시간 일반 메시지 수 내림차순, 같으면 그 작품 방들의 최근 메시지 시각, 그다음 작품 id 최신순. */
    @Query(nativeQuery = true, value = """
            SELECT w.id AS workId, e.isbn13 AS isbn13, w.title AS title, w.author AS author,
                   e.thumbnail_url AS thumbnailUrl, t.cnt AS count
            FROM (SELECT r.work_id, COUNT(*) AS cnt, MAX(m.created_at) AS last_at
                  FROM chat_message m
                  JOIN chat_room r ON r.id = m.room_id
                  WHERE m.type = 'TALK' AND m.created_at >= :since
                  GROUP BY r.work_id) t
            JOIN work w ON w.id = t.work_id
            JOIN edition e ON e.id = (SELECT MIN(e2.id) FROM edition e2 WHERE e2.work_id = w.id)
            ORDER BY t.cnt DESC, t.last_at DESC, w.id DESC
            LIMIT :limit
            """)
    List<WorkRankRow> findMostTalked(@Param("since") LocalDateTime since, @Param("limit") int limit);

    /**
     * 작품별 한 번 이상 완독한 회원(서재) 수 내림차순, 같으면 작품 id 최신순. 책 상세 readerCount와 같은 기준.
     * 사진으로 등록한 책(work.owner_member_id 있음)은 그 회원만 쓰는 책이라 뺀다(shelf-3d.md 5.2).
     */
    @Query(nativeQuery = true, value = """
            SELECT w.id AS workId, e.isbn13 AS isbn13, w.title AS title, w.author AS author,
                   e.thumbnail_url AS thumbnailUrl, t.cnt AS count
            FROM (SELECT ed.work_id, COUNT(DISTINCT sb.bookshelf_id) AS cnt
                  FROM shelf_book sb
                  JOIN edition ed ON ed.id = sb.edition_id
                  WHERE sb.read_count >= 1
                  GROUP BY ed.work_id) t
            JOIN work w ON w.id = t.work_id
            JOIN edition e ON e.id = (SELECT MIN(e2.id) FROM edition e2 WHERE e2.work_id = w.id)
            WHERE w.owner_member_id IS NULL
            ORDER BY t.cnt DESC, w.id DESC
            LIMIT :limit
            """)
    List<WorkRankRow> findMostRead(@Param("limit") int limit);
}
