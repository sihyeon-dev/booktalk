package com.booktalk.library.repository;

import com.booktalk.library.entity.Item;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ItemRepository extends JpaRepository<Item, Long> {

    /** 아이템 정의 전부(해금 순서) */
    List<Item> findAllByOrderBySortOrderAsc();
}
