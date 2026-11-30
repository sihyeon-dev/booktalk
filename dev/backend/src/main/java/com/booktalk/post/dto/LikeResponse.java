package com.booktalk.post.dto;

/** 추천 결과. 상세를 다시 부르면 조회 수가 오르므로 바뀐 값을 바로 돌려준다. */
public record LikeResponse(int likeCount, boolean liked) {
}
