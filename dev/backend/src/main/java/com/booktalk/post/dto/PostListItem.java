package com.booktalk.post.dto;

import com.booktalk.post.entity.PostCategory;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/** 목록 한 항목 (api-spec.md 7장). PostRepository.search의 조회 결과로 바로 만든다. */
public record PostListItem(
        Long postId,
        PostCategory category,
        String title,
        String nickname,
        int commentCount,
        int likeCount,
        int viewCount,
        LocalDateTime createdAt
) {

    public PostListItem {
        createdAt = createdAt.truncatedTo(ChronoUnit.SECONDS);
    }
}
