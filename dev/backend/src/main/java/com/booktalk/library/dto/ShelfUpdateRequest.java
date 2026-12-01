package com.booktalk.library.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 내 서재 설정 변경 (api-spec.md 5.1 PATCH /api/shelves/me). 바꿀 값만 보낸다(없거나 null이면 그대로).
 * 꾸미기 값 theme은 형식이 정해지지 않아(⑧) 아직 받지 않는다.
 */
public record ShelfUpdateRequest(
        @JsonProperty("isPublic") Boolean isPublic
) {

    public boolean isEmpty() {
        return isPublic == null;
    }
}
