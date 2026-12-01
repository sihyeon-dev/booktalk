package com.booktalk.chat.repository;

import com.booktalk.chat.entity.ChatRoomTag;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatRoomTagRepository extends JpaRepository<ChatRoomTag, Long> {

    /** 입력한 순서(id순)대로 돌려준다. */
    @Query("select t from ChatRoomTag t where t.room.id in :roomIds order by t.id")
    List<ChatRoomTag> findAllByRoomIds(@Param("roomIds") Collection<Long> roomIds);
}
