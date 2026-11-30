package com.booktalk.library.dto;

/** 완독 처리 응답 (api-spec.md 5.1) */
public record ShelfBookFinishResponse(ShelfBookResponse shelfBook, UnlockedResponse unlocked) {
}
