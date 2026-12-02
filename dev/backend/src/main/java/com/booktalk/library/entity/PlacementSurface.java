package com.booktalk.library.entity;

import java.util.Arrays;
import java.util.Set;

/**
 * 아이템을 놓은 면 (shelf-3d.md 6.2, shelf_item.surface). 아이템마다 놓을 수 있는 면은 item.slot_type으로 정하고,
 * 그 면 안의 위치(좌표)는 회원이 고른다. 면의 실제 모양(가구 윗면이 어디인지 등)과 물건끼리 겹치는지는 프론트가 계산한다.
 */
public enum PlacementSurface {
    FLOOR(true, SlotType.FLOOR),
    WALL(false, SlotType.WALL),
    WINDOW(false, SlotType.WINDOW),
    FURNITURE_TOP(true, SlotType.DESK, SlotType.SHELF_TOP),
    CEILING(false, SlotType.CEILING);

    /** 방 크기(미터). 방 가운데 바닥이 원점이고 좌표가 이 상자 밖이면 받지 않는다(3D 방 roomSpec.ROOM과 같은 값) */
    public static final double ROOM_HALF_WIDTH = 4.0;
    public static final double ROOM_HALF_DEPTH = 2.5;
    public static final double ROOM_HEIGHT = 3.4;

    private final boolean rotatable;
    private final Set<SlotType> accepts;

    PlacementSurface(boolean rotatable, SlotType... accepts) {
        this.rotatable = rotatable;
        this.accepts = Set.of(accepts);
    }

    /** 이 종류의 아이템을 이 면에 놓을 수 있는가 */
    public boolean accepts(SlotType slotType) {
        return accepts.contains(slotType);
    }

    /** 바닥·가구 위 물건만 45도씩 돌릴 수 있다 */
    public boolean isRotatable() {
        return rotatable;
    }

    /** 좌표가 방 안이고 회전이 45도 단위(0~315, 돌릴 수 없는 면은 0)인가 */
    public boolean isValid(double x, double y, double z, int rotation) {
        boolean inRoom = Math.abs(x) <= ROOM_HALF_WIDTH && Math.abs(z) <= ROOM_HALF_DEPTH && y >= 0 && y <= ROOM_HEIGHT;
        boolean rotationOk = rotation >= 0 && rotation < 360 && rotation % 45 == 0 && (rotatable || rotation == 0);
        return inRoom && rotationOk;
    }

    /** 없는 이름이면 null */
    public static PlacementSurface parse(String name) {
        return Arrays.stream(values()).filter(surface -> surface.name().equals(name)).findFirst().orElse(null);
    }
}
