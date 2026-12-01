package com.booktalk.library.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * item 테이블 (db-design.md 4장): 꾸미기 아이템 정의. 시드(V2__seed_items.sql)로만 넣고 화면에서 바꾸지 않는다(읽기 전용).
 * 해금 조건은 지금 READ_COUNT(최고 읽은 권수)만 있다(prd.md 4.4).
 */
@Getter
@Entity
@Table(name = "item")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Item {

    /** 지금 쓰는 유일한 해금 조건 */
    public static final String UNLOCK_BY_READ_COUNT = "READ_COUNT";

    @Id
    private Long id;

    @Column(nullable = false, length = 50, updatable = false)
    private String code;

    @Column(nullable = false, length = 50, updatable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "slot_type", nullable = false, length = 20, updatable = false)
    private SlotType slotType;

    @Column(name = "unlock_type", nullable = false, length = 20, updatable = false)
    private String unlockType;

    @Column(name = "unlock_value", nullable = false, updatable = false)
    private int unlockValue;

    @Enumerated(EnumType.STRING)
    @Column(name = "min_stage", nullable = false, length = 20, updatable = false)
    private ShelfStage minStage;

    @Column(name = "sort_order", nullable = false, updatable = false)
    private int sortOrder;

    /**
     * 최고 읽은 권수가 기준값 이상이고 지금 단계가 쓸 수 있는 단계 이상이면 열린다.
     * 단계 경계값은 설정으로 바뀔 수 있어(시연) 권수만으로 판단하지 않고 단계도 함께 본다.
     */
    public boolean isUnlockedAt(int maxReadCount, ShelfStage stage) {
        return UNLOCK_BY_READ_COUNT.equals(unlockType)
                && maxReadCount >= unlockValue
                && stage.compareTo(minStage) >= 0;
    }
}
