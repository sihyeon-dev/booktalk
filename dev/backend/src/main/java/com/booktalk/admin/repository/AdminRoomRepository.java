package com.booktalk.admin.repository;

import com.booktalk.chat.entity.ChatRoom;
import com.booktalk.chat.entity.RoomStatus;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** 관리자용 대화방 목록 (api-spec.md 9장). 종료·폐쇄된 방도 포함하고, 방장은 비어 있을 수 있다(전원 퇴장). */
public interface AdminRoomRepository extends Repository<ChatRoom, Long> {

    String SEARCH_WHERE = """
            where (:status is null or r.status = :status)
              and (:keyword is null or r.title like :keyword or w.title like :keyword)
            """;

    @Query(value = "select r from ChatRoom r join fetch r.work w left join fetch r.owner " + SEARCH_WHERE
            + " order by r.id desc",
            countQuery = "select count(r) from ChatRoom r join r.work w " + SEARCH_WHERE)
    Page<ChatRoom> search(@Param("status") RoomStatus status, @Param("keyword") String keyword, Pageable pageable);

    @Query("select r from ChatRoom r left join fetch r.owner where r.id in :ids")
    List<ChatRoom> findAllWithOwner(@Param("ids") Collection<Long> ids);
}
