package com.booktalk.admin.dto;

import com.booktalk.post.entity.Post;
import com.booktalk.post.entity.PostCategory;
import java.time.LocalDateTime;

/** 관리자 게시글 표의 한 줄 (api-spec.md 9장). deletedAt이 있으면 삭제된 글이다. */
public record AdminPostItem(Long postId, PostCategory category, String title, String writerNickname,
                            int commentCount, LocalDateTime createdAt, LocalDateTime deletedAt) {

    public static AdminPostItem from(Post post) {
        return new AdminPostItem(post.getId(), post.getCategory(), post.getTitle(), post.getWriter().getNickname(),
                post.getCommentCount(), post.getCreatedAt(), post.getDeletedAt());
    }
}
