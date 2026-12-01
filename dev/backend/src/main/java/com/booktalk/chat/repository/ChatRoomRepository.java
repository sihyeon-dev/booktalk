package com.booktalk.chat.repository;

import com.booktalk.chat.entity.ChatRoom;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * 대화방 목록은 정렬마다 쿼리를 따로 둔다(api-spec.md 4.1). 방 id만 먼저 뽑고, 카드 값은 서비스가 id 묶음으로 채운다.
 * 정렬 끝에 항상 id를 붙인다. 같은 값(메시지 0건 등)이 많을 때 페이지 사이에서 방이 겹치거나 빠지지 않게 하기 위해서다.
 * keyword는 LIKE 패턴(%...%, 특수문자 이스케이프)이거나 null이고, 방 제목·태그·작품 제목에서 찾는다.
 */
public interface ChatRoomRepository extends JpaRepository<ChatRoom, Long> {

    String KEYWORD_FILTER = """
            (:keyword IS NULL OR r.title LIKE :keyword OR w.title LIKE :keyword
             OR EXISTS (SELECT 1 FROM chat_room_tag t WHERE t.room_id = r.id AND t.name LIKE :keyword))
            """;

    String MINE_FROM = """
            FROM chat_room r
            JOIN work w ON w.id = r.work_id
            JOIN chat_participant p ON p.room_id = r.id AND p.member_id = :memberId AND p.left_at IS NULL
            WHERE
            """;

    /** 대화방 탐색·인기: 최근 24시간 일반 메시지 수, 같으면 최근 메시지 시각 (prd.md 4.3). */
    @Query(nativeQuery = true, value = """
            SELECT r.id
            FROM chat_room r
            JOIN work w ON w.id = r.work_id
            LEFT JOIN (SELECT m.room_id, COUNT(*) AS cnt
                       FROM chat_message m
                       WHERE m.type = 'TALK' AND m.created_at >= :since
                       GROUP BY m.room_id) c ON c.room_id = r.id
            WHERE r.status = 'OPEN' AND """ + KEYWORD_FILTER + """
            ORDER BY COALESCE(c.cnt, 0) DESC, r.last_message_at DESC, r.id DESC
            LIMIT :limit OFFSET :offset
            """)
    List<Long> findExplorePopularIds(@Param("since") LocalDateTime since, @Param("keyword") String keyword,
                                     @Param("limit") int limit, @Param("offset") long offset);

    /**
     * 책 상세의 대화방 카드: 이 작품의 진행 중인 방, 정렬은 탐색·인기와 같다(지금 대화가 활발한 방부터).
     * 인덱스 (work_id, status)를 탄다.
     */
    @Query(nativeQuery = true, value = """
            SELECT r.id
            FROM chat_room r
            LEFT JOIN (SELECT m.room_id, COUNT(*) AS cnt
                       FROM chat_message m
                       WHERE m.type = 'TALK' AND m.created_at >= :since
                       GROUP BY m.room_id) c ON c.room_id = r.id
            WHERE r.work_id = :workId AND r.status = 'OPEN'
            ORDER BY COALESCE(c.cnt, 0) DESC, r.last_message_at DESC, r.id DESC
            LIMIT :limit OFFSET :offset
            """)
    List<Long> findWorkPopularIds(@Param("workId") Long workId, @Param("since") LocalDateTime since,
                                  @Param("limit") int limit, @Param("offset") long offset);

    /** 대화방 탐색·최신: 개설 시각. */
    @Query(nativeQuery = true, value = """
            SELECT r.id
            FROM chat_room r
            JOIN work w ON w.id = r.work_id
            WHERE r.status = 'OPEN' AND """ + KEYWORD_FILTER + """
            ORDER BY r.created_at DESC, r.id DESC
            LIMIT :limit OFFSET :offset
            """)
    List<Long> findExploreLatestIds(@Param("keyword") String keyword,
                                    @Param("limit") int limit, @Param("offset") long offset);

    /** 내 대화방·최근 메시지순: 메시지가 없는 방은 내가 들어온 시각으로 줄 세운다. 종료·폐쇄된 방도 포함. */
    @Query(nativeQuery = true, value = "SELECT r.id " + MINE_FROM + KEYWORD_FILTER + """
            ORDER BY COALESCE(r.last_message_at, p.joined_at) DESC, r.id DESC
            LIMIT :limit OFFSET :offset
            """)
    List<Long> findMineRecentMessageIds(@Param("memberId") Long memberId, @Param("keyword") String keyword,
                                        @Param("limit") int limit, @Param("offset") long offset);

    /** 내 대화방·입장순: 최근에 들어온 방부터. */
    @Query(nativeQuery = true, value = "SELECT r.id " + MINE_FROM + KEYWORD_FILTER + """
            ORDER BY p.joined_at DESC, r.id DESC
            LIMIT :limit OFFSET :offset
            """)
    List<Long> findMineJoinedIds(@Param("memberId") Long memberId, @Param("keyword") String keyword,
                                 @Param("limit") int limit, @Param("offset") long offset);

    /** 카드에 쓰는 작품·판본을 함께 읽는다. 순서는 보장하지 않으므로 부른 쪽이 id 순서로 다시 맞춘다. */
    @Query("select r from ChatRoom r join fetch r.work join fetch r.edition where r.id in :ids")
    List<ChatRoom> findAllWithBookByIdIn(@Param("ids") Collection<Long> ids);

    /**
     * 입장·나가기에서 방 행을 잠근다(SELECT ... FOR UPDATE). 정원 확인과 방장 위임이 동시에 꼬이지 않게
     * 같은 방의 변경을 한 줄로 세운다. 트랜잭션에서 가장 먼저 불러야 뒤의 조회가 잠금 이후 값을 본다.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ChatRoom r where r.id = :id")
    Optional<ChatRoom> findByIdForUpdate(@Param("id") Long id);
}
