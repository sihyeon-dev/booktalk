package com.booktalk.library.dto;

/** 서재 좋아요 결과 (api-spec.md 5.2). 바뀐 좋아요 수를 바로 돌려줘 서재 정보를 다시 부르지 않아도 된다. */
public record ShelfLikeResponse(int likeCount, boolean liked) {
}
