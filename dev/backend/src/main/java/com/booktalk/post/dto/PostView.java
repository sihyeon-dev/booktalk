package com.booktalk.post.dto;

import org.springframework.data.domain.Sort;

/** 목록 전환 (api-spec.md 7장 view). 정렬만 다르다. */
public enum PostView {
    /** 전체글: 최신순 */
    ALL(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))),
    /** 인기글: 추천 수, 같으면 최신순 */
    POPULAR(Sort.by(Sort.Order.desc("likeCount"), Sort.Order.desc("createdAt"), Sort.Order.desc("id")));

    private final Sort sort;

    PostView(Sort sort) {
        this.sort = sort;
    }

    public Sort sort() {
        return sort;
    }
}
