package com.booktalk.library.repository;

import com.booktalk.library.entity.ShelfItem;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShelfItemRepository extends JpaRepository<ShelfItem, Long> {

    /** 그 서재가 얻은 아이템 전부(아이템 정의를 함께 읽음) */
    @Query("select si from ShelfItem si join fetch si.item where si.bookshelf.id = :shelfId")
    List<ShelfItem> findWithItemByShelfId(@Param("shelfId") Long shelfId);
}
