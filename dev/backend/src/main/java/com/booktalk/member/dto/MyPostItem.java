package com.booktalk.member.dto;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * 마이페이지 "내가 쓴 글" 한 줄 (api-spec.md 2장). MyActivityRepository의 조회 결과로 바로 만든다.
 * category는 post 패키지의 enum을 가져오지 않으려고 문자열(GENERAL·RECOMMEND)로 받는다(member는 post에 의존하지 않음).
 */
public record MyPostItem(
        Long postId,
        String category,
        String title,
        int commentCount,
        int likeCount,
        int viewCount,
        LocalDateTime createdAt
) {

    public MyPostItem {
        createdAt = createdAt.truncatedTo(ChronoUnit.SECONDS);
    }
}
