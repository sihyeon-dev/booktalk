package com.booktalk.admin.dto;

import com.booktalk.post.entity.Comment;
import java.time.LocalDateTime;

/** 관리자 댓글 표의 한 줄 (api-spec.md 9장). 어느 글의 댓글인지 함께 준다. */
public record AdminCommentItem(Long commentId, Long postId, String postTitle, String content,
                               String writerNickname, LocalDateTime createdAt, LocalDateTime deletedAt) {

    public static AdminCommentItem from(Comment comment) {
        return new AdminCommentItem(comment.getId(), comment.getPost().getId(), comment.getPost().getTitle(),
                comment.getContent(), comment.getWriter().getNickname(), comment.getCreatedAt(),
                comment.getDeletedAt());
    }
}
