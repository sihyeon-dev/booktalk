package com.booktalk.library.dto;

import com.booktalk.library.entity.Item;
import com.booktalk.library.entity.ShelfSlot;
import com.booktalk.library.entity.ShelfStage;
import com.booktalk.library.entity.SlotType;

/**
 * 아이템 한 개 (api-spec.md 5.1 GET /api/shelves/me/items). 잠긴 아이템도 기준값과 함께 보여 준다.
 * slot은 놓은 자리, 보관함에 있거나 잠겼으면 null.
 */
public record ShelfItemResponse(
        Long itemId,
        String code,
        String name,
        SlotType slotType,
        ShelfStage minStage,
        String unlockType,
        int unlockValue,
        boolean unlocked,
        ShelfSlot slot
) {

    public static ShelfItemResponse of(Item item, boolean unlocked, ShelfSlot slot) {
        return new ShelfItemResponse(item.getId(), item.getCode(), item.getName(), item.getSlotType(),
                item.getMinStage(), item.getUnlockType(), item.getUnlockValue(), unlocked, slot);
    }
}
