package com.booktalk.library.dto;

import com.booktalk.library.entity.PlacementSurface;
import com.booktalk.library.entity.ShelfItem;

/** 놓은 곳: 면, 좌표(미터), 회전(도). 보관함에 있으면 null로 내려 준다 (api-spec.md 5.1) */
public record Placement(PlacementSurface surface, double x, double y, double z, int rotation) {

    public static Placement of(ShelfItem shelfItem) {
        if (shelfItem == null || !shelfItem.isPlaced()) {
            return null;
        }
        return new Placement(shelfItem.getSurface(), shelfItem.getPosX().doubleValue(), shelfItem.getPosY().doubleValue(),
                shelfItem.getPosZ().doubleValue(), shelfItem.getRotation());
    }
}
