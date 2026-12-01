package com.booktalk.library.dto;

import com.booktalk.library.entity.Bookshelf;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 다른 사람의 서재 정보 (api-spec.md 5.2). 내 서재 정보(5.1)와 같은 칸에 liked·mine을 더한다.
 * liked는 서재 좋아요(⑧)를 만들기 전까지 항상 false다.
 */
public record ShelfViewResponse(
        Long shelfId,
        String nickname,
        @JsonProperty("isPublic") boolean isPublic,
        String theme,
        ShelfResponse.Stats stats,
        ShelfResponse.Decor decor,
        boolean liked,
        boolean mine
) {

    public static ShelfViewResponse of(Bookshelf shelf, ShelfResponse.Stats stats, ShelfResponse.Decor decor,
                                       boolean mine) {
        return new ShelfViewResponse(shelf.getId(), shelf.getMember().getNickname(), shelf.isPublicShelf(),
                shelf.getTheme(), stats, decor, false, mine);
    }
}
