package com.booktalk.chat.repository;

import com.booktalk.chat.entity.ChatMessage;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    /** 카드의 메시지 수: 일반 메시지만 (db-design.md 6장). */
    @Query("""
            select new com.booktalk.chat.repository.RoomCount(m.room.id, count(m))
            from ChatMessage m
            where m.room.id in :roomIds and m.type = com.booktalk.chat.entity.MessageType.TALK
            group by m.room.id
            """)
    List<RoomCount> countTalkByRoomIds(@Param("roomIds") Collection<Long> roomIds);

    /** 카드의 최근 메시지: 방마다 가장 최근 일반 메시지 1건과 보낸 사람. */
    @Query("""
            select m from ChatMessage m left join fetch m.sender
            where m.id in (select max(m2.id) from ChatMessage m2
                           where m2.room.id in :roomIds and m2.type = com.booktalk.chat.entity.MessageType.TALK
                           group by m2.room.id)
            """)
    List<ChatMessage> findLastTalkByRoomIds(@Param("roomIds") Collection<Long> roomIds);
}
