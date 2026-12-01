package com.booktalk.library.dto;

/** 아이템 놓기·옮기기 { "slot": "DESK_LEFT" }, 보관함으로 { "slot": null } (api-spec.md 5.1) */
public record ShelfItemSlotRequest(String slot) {
}
