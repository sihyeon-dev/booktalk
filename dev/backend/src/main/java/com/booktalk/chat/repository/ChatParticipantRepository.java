package com.booktalk.chat.repository;

import com.booktalk.chat.entity.ChatParticipant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatParticipantRepository extends JpaRepository<ChatParticipant, Long> {

    /** 나간 줄도 돌려준다(다시 들어오면 같은 줄을 쓰므로). */
    Optional<ChatParticipant> findByRoomIdAndMemberId(Long roomId, Long memberId);

    long countByRoomIdAndLeftAtIsNull(Long roomId);

    boolean existsByRoomIdAndMemberIdAndLeftAtIsNull(Long roomId, Long memberId);

    /** 참여자 목록(오른쪽 영역). 방장을 앞에 두는 정렬은 서비스가 한다. */
    @Query("""
            select p from ChatParticipant p join fetch p.member
            where p.room.id = :roomId and p.leftAt is null
            order by p.joinedAt asc, p.id asc
            """)
    List<ChatParticipant> findActiveWithMember(@Param("roomId") Long roomId);

    /** 방장 위임 대상: 나가는 사람을 뺀 참여자 중 가장 먼저 들어온 사람 (prd.md 4.3). */
    @Query("""
            select p from ChatParticipant p join fetch p.member
            where p.room.id = :roomId and p.leftAt is null and p.member.id <> :exceptMemberId
            order by p.joinedAt asc, p.id asc
            limit 1
            """)
    Optional<ChatParticipant> findNextOwner(@Param("roomId") Long roomId,
                                            @Param("exceptMemberId") Long exceptMemberId);

    @Query("""
            select new com.booktalk.chat.repository.RoomCount(p.room.id, count(p))
            from ChatParticipant p
            where p.room.id in :roomIds and p.leftAt is null
            group by p.room.id
            """)
    List<RoomCount> countActiveByRoomIds(@Param("roomIds") Collection<Long> roomIds);

    /** 이 방들 중 내가 참여 중인 방 id (카드의 joined). */
    @Query("""
            select p.room.id from ChatParticipant p
            where p.member.id = :memberId and p.leftAt is null and p.room.id in :roomIds
            """)
    List<Long> findActiveRoomIds(@Param("memberId") Long memberId, @Param("roomIds") Collection<Long> roomIds);
}
