package com.booktalk.library.dto;

import com.booktalk.library.entity.Bookshelf;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 다른 사람의 서재 정보 (api-spec.md 5.2). 내 서재 정보(5.1)와 같은 칸에 liked·mine을 더한다.
 * liked는 보는 사람이 이 서재에 좋아요를 눌렀는지(비회원·내 서재는 false).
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
                                       boolean liked, boolean mine) {
        return new ShelfViewResponse(shelf.getId(), shelf.getMember().getNickname(), shelf.isPublicShelf(),
                shelf.getTheme(), stats, decor, liked, mine);
    }
}
