package com.booktalk.member.dto;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/** 마이페이지 "내 댓글" 한 줄 (api-spec.md 2장). 어느 글의 댓글인지 함께 줘서 글 상세로 갈 수 있게 한다. */
public record MyCommentItem(
        Long commentId,
        Long postId,
        String postTitle,
        String content,
        LocalDateTime createdAt
) {

    public MyCommentItem {
        createdAt = createdAt.truncatedTo(ChronoUnit.SECONDS);
    }
}
