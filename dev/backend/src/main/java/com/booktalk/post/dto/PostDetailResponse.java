package com.booktalk.post.dto;

import com.booktalk.book.entity.Edition;
import com.booktalk.post.entity.Post;
import com.booktalk.post.entity.PostCategory;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/** 글 상세 (api-spec.md 7장). liked·mine은 비회원이면 false. */
public record PostDetailResponse(
        Long postId,
        PostCategory category,
        String title,
        String content,
        WriterResponse writer,
        Book book,
        int viewCount,
        int likeCount,
        int commentCount,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        boolean liked,
        boolean mine
) {

    /** 책추천 글의 책 카드. 값은 글에 연결한 판본의 것이다. */
    public record Book(Long workId, String isbn13, String title, String thumbnailUrl) {

        static Book from(Edition edition) {
            return new Book(edition.getWork().getId(), edition.getIsbn13(), edition.getTitle(),
                    edition.getThumbnailUrl());
        }
    }

    public static PostDetailResponse from(Post post, boolean liked, boolean mine) {
        return new PostDetailResponse(
                post.getId(), post.getCategory(), post.getTitle(), post.getContent(),
                WriterResponse.from(post.getWriter()),
                post.getEdition() == null ? null : Book.from(post.getEdition()),
                post.getViewCount(), post.getLikeCount(), post.getCommentCount(),
                post.getCreatedAt().truncatedTo(ChronoUnit.SECONDS),
                post.getUpdatedAt().truncatedTo(ChronoUnit.SECONDS),
                liked, mine);
    }
}
