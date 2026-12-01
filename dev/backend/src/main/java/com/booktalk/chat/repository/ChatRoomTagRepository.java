package com.booktalk.chat.repository;

import com.booktalk.chat.entity.ChatRoomTag;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatRoomTagRepository extends JpaRepository<ChatRoomTag, Long> {

    /** 입력한 순서(id순)대로 돌려준다. */
    @Query("select t from ChatRoomTag t where t.room.id in :roomIds order by t.id")
    List<ChatRoomTag> findAllByRoomIds(@Param("roomIds") Collection<Long> roomIds);

    /** 방 설정에서 태그를 통째로 바꿀 때. 바로 DELETE를 실행해, 이어서 같은 이름을 넣어도 유니크 키에 걸리지 않는다. */
    @Modifying
    @Query("delete from ChatRoomTag t where t.room.id = :roomId")
    void deleteAllByRoomId(@Param("roomId") Long roomId);
}
