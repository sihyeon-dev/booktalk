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
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * shelf_item 테이블 (db-design.md 4장): 서재가 얻은 아이템과 놓은 곳(면·좌표·회전, shelf-3d.md 6.2).
 * surface가 null이면 보관함에 있고 좌표·회전도 null이다. 한 서재에 같은 아이템은 한 줄(유니크 키).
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
    @Column(length = 20)
    private PlacementSurface surface;

    @Column(name = "pos_x", precision = 5, scale = 2)
    private BigDecimal posX;

    @Column(name = "pos_y", precision = 5, scale = 2)
    private BigDecimal posY;

    @Column(name = "pos_z", precision = 5, scale = 2)
    private BigDecimal posZ;

    private Short rotation;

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

    /** 면 위 좌표(미터, 소수 둘째 자리까지)와 회전(도)으로 놓거나 옮긴다. 검사는 부르는 쪽(ShelfDecorService)이 한다. */
    public void placeAt(PlacementSurface surface, double x, double y, double z, int rotation) {
        this.surface = surface;
        this.posX = meters(x);
        this.posY = meters(y);
        this.posZ = meters(z);
        this.rotation = (short) rotation;
    }

    /** 보관함으로 뺀다 */
    public void store() {
        this.surface = null;
        this.posX = null;
        this.posY = null;
        this.posZ = null;
        this.rotation = null;
    }

    public boolean isPlaced() {
        return surface != null;
    }

    private static BigDecimal meters(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }
}
