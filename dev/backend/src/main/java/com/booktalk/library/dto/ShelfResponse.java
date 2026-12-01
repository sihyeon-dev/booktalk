package com.booktalk.library.dto;

import com.booktalk.library.entity.Bookshelf;
import com.booktalk.library.entity.ShelfSlot;
import com.booktalk.library.entity.ShelfStage;
import com.booktalk.library.entity.SlotType;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/** 내 서재 정보 (api-spec.md 5.1) */
public record ShelfResponse(
        Long shelfId,
        String nickname,
        @JsonProperty("isPublic") boolean isPublic,
        String theme,
        Stats stats,
        Decor decor
) {

    public record Stats(long bookCount, long readCount, long finishedThisMonth, long likeCount) {
    }

    /**
     * 꾸미기 (api-spec.md 5.1). 단계·자리·아이템 코드만 담고 그리는 방식은 프론트가 정한다.
     * maxReadCount: 단계를 정하는 최고 읽은 권수(내려가지 않음), slots: 지금 단계에서 쓸 수 있는 자리,
     * placedItems: 자리에 놓인 아이템(보관함에 있는 것은 빠짐). 계산은 ShelfDecorService.decor.
     */
    public record Decor(ShelfStage stage, int maxReadCount, NextStage nextStage, List<Slot> slots,
                        List<PlacedItem> placedItems) {
    }

    public record NextStage(ShelfStage stage, int readCountNeeded) {
    }

    public record Slot(ShelfSlot slot, SlotType slotType) {
    }

    public record PlacedItem(Long itemId, String code, String name, ShelfSlot slot) {
    }

    public static ShelfResponse of(Bookshelf shelf, Stats stats, Decor decor) {
        return new ShelfResponse(shelf.getId(), shelf.getMember().getNickname(), shelf.isPublicShelf(),
                shelf.getTheme(), stats, decor);
    }
}
