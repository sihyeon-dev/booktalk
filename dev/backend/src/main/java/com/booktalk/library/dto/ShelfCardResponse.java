package com.booktalk.library.dto;

import com.booktalk.library.entity.Bookshelf;
import java.util.List;

/**
 * 서재 탐색 카드 (api-spec.md 5.2). 책등 미리보기는 최근 담은 책 5권(새로 담은 것부터).
 */
public record ShelfCardResponse(
        Long shelfId,
        String nickname,
        int bookCount,
        int likeCount,
        List<Spine> spinePreview
) {

    /** 책등 미리보기 한 권: 담은 판본의 제목과 서재 책의 책등 색 */
    public record Spine(String title, String spineColor) {
    }

    public static ShelfCardResponse of(Bookshelf shelf, List<Spine> spinePreview) {
        return new ShelfCardResponse(shelf.getId(), shelf.getMember().getNickname(), shelf.getBookCount(),
                shelf.getLikeCount(), spinePreview);
    }
}
