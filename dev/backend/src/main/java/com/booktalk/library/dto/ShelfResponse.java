package com.booktalk.library.dto;

import com.booktalk.library.entity.Bookshelf;
import com.booktalk.library.entity.ShelfStage;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/** 내 서재 정보 (api-spec.md 5.1). decor.placedItems는 서재 꾸미기(⑧) 전까지 빈 배열이다. */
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

    public record Decor(ShelfStage stage, NextStage nextStage, List<PlacedItem> placedItems) {

        /** 지금 단계와 다음 단계(마지막 단계면 null)를 최고 읽은 권수로 계산한다. */
        public static Decor of(int maxReadCount, List<Integer> thresholds) {
            ShelfStage stage = ShelfStage.of(maxReadCount, thresholds);
            ShelfStage next = stage.next();
            return new Decor(stage,
                    next == null ? null : new NextStage(next, next.requiredReadCount(thresholds)),
                    List.of());
        }
    }

    public record NextStage(ShelfStage stage, int readCountNeeded) {
    }

    public record PlacedItem(Long itemId, String code, String slot) {
    }

    public static ShelfResponse of(Bookshelf shelf, Stats stats, Decor decor) {
        return new ShelfResponse(shelf.getId(), shelf.getMember().getNickname(), shelf.isPublicShelf(),
                shelf.getTheme(), stats, decor);
    }
}
