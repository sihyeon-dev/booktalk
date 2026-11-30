package com.booktalk.library.dto;

import com.booktalk.library.entity.ShelfStage;
import java.util.List;

/**
 * 완독으로 새로 얻은 것 (api-spec.md 5.1). stage는 이번 완독으로 단계가 올랐을 때만 값이 있다.
 * items는 아이템 해금(⑧)을 만들기 전까지 빈 배열이다.
 */
public record UnlockedResponse(ShelfStage stage, List<Item> items) {

    public record Item(Long itemId, String code, String name) {
    }

    public static UnlockedResponse stageOnly(ShelfStage raisedStage) {
        return new UnlockedResponse(raisedStage, List.of());
    }
}
