package com.booktalk.library.dto;

import jakarta.validation.constraints.NotNull;
import java.util.List;

/** 순서 저장 (api-spec.md 5.1): 책장의 모든 책 id를 원하는 순서로 */
public record ShelfBookOrderRequest(
        @NotNull(message = "책 순서를 보내 주세요.")
        List<@NotNull(message = "책 id가 비어 있습니다.") Long> shelfBookIds
) {
}
