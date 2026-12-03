package com.booktalk.library.dto;

/**
 * 아이템 놓기·옮기기 { "surface": "FLOOR", "x": 1.25, "y": 0, "z": -1.5, "rotation": 45 },
 * 보관함으로 { "surface": null } (api-spec.md 5.1, shelf-3d.md 6.2). 좌표는 미터, 회전은 도(45도 단위, 없으면 0).
 */
public record ShelfItemPlacementRequest(String surface, Double x, Double y, Double z, Integer rotation) {
}
