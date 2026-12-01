package com.booktalk.library.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * shelf_item 테이블 (db-design.md 4장): 서재가 얻은 아이템과 놓은 자리. slot이 null이면 보관함에 있다.
 * 한 서재에 같은 아이템은 한 줄, 한 자리에는 아이템 하나(유니크 키 두 개).
 */
@Getter
@Entity
@Table(name = "shelf_item")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ShelfItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bookshelf_id", nullable = false, updatable = false)
    private Bookshelf bookshelf;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false, updatable = false)
    private Item item;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private ShelfSlot slot;

    @Column(name = "acquired_at", nullable = false, updatable = false)
    private LocalDateTime acquiredAt;

    private ShelfItem(Bookshelf bookshelf, Item item, LocalDateTime acquiredAt) {
        this.bookshelf = bookshelf;
        this.item = item;
        this.acquiredAt = acquiredAt;
    }

    /** 아이템을 얻는다. 처음에는 보관함에 둔다. */
    public static ShelfItem acquire(Bookshelf bookshelf, Item item, LocalDateTime acquiredAt) {
        return new ShelfItem(bookshelf, item, acquiredAt);
    }

    /** 자리에 놓거나 옮긴다. null이면 보관함으로 뺀다. */
    public void placeAt(ShelfSlot slot) {
        this.slot = slot;
    }
}
