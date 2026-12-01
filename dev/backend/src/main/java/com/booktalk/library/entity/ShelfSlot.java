package com.booktalk.library.entity;

import java.util.Arrays;
import java.util.List;

/**
 * 서재의 자리 (prd.md 4.4 "단계마다 놓을 수 있는 자리", shelf_item.slot). 위 단계는 아래 단계의 자리를 이어받는다:
 * 책상 4개 → 작은 책장 9개 → 도서관 14개. 자리가 화면 어디에 그려지는지는 프론트가 정한다(데이터와 표현 분리).
 */
public enum ShelfSlot {
    DESK_LEFT(SlotType.DESK, ShelfStage.DESK),
    DESK_RIGHT(SlotType.DESK, ShelfStage.DESK),
    WALL_1(SlotType.WALL, ShelfStage.DESK),
    WINDOW_1(SlotType.WINDOW, ShelfStage.DESK),
    SHELF_TOP_1(SlotType.SHELF_TOP, ShelfStage.SMALL_SHELF),
    SHELF_TOP_2(SlotType.SHELF_TOP, ShelfStage.SMALL_SHELF),
    WALL_2(SlotType.WALL, ShelfStage.SMALL_SHELF),
    FLOOR_1(SlotType.FLOOR, ShelfStage.SMALL_SHELF),
    FLOOR_2(SlotType.FLOOR, ShelfStage.SMALL_SHELF),
    SHELF_TOP_3(SlotType.SHELF_TOP, ShelfStage.LIBRARY),
    WALL_3(SlotType.WALL, ShelfStage.LIBRARY),
    FLOOR_3(SlotType.FLOOR, ShelfStage.LIBRARY),
    CEILING_1(SlotType.CEILING, ShelfStage.LIBRARY),
    WINDOW_2(SlotType.WINDOW, ShelfStage.LIBRARY);

    private final SlotType type;
    private final ShelfStage minStage;

    ShelfSlot(SlotType type, ShelfStage minStage) {
        this.type = type;
        this.minStage = minStage;
    }

    public SlotType type() {
        return type;
    }

    /** 그 단계에서 쓸 수 있는 자리인가 */
    public boolean isOpenAt(ShelfStage stage) {
        return stage.compareTo(minStage) >= 0;
    }

    /** 그 단계에서 쓸 수 있는 자리 전부(선언 순서) */
    public static List<ShelfSlot> openAt(ShelfStage stage) {
        return Arrays.stream(values()).filter(slot -> slot.isOpenAt(stage)).toList();
    }

    /** 없는 이름이면 null */
    public static ShelfSlot parse(String name) {
        return Arrays.stream(values()).filter(slot -> slot.name().equals(name)).findFirst().orElse(null);
    }
}
