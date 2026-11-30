package com.booktalk.post.dto;

import com.booktalk.post.entity.Comment;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/** 댓글 한 건 (api-spec.md 7장). 삭제한 댓글은 자리만 남기고 작성자·내용을 보내지 않는다. */
public record CommentResponse(
        Long commentId,
        WriterResponse writer,
        String content,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        boolean deleted,
        boolean mine
) {

    /** memberId는 비회원이면 null. */
    public static CommentResponse from(Comment comment, Long memberId) {
        boolean deleted = comment.isDeleted();
        return new CommentResponse(
                comment.getId(),
                deleted ? null : WriterResponse.from(comment.getWriter()),
                deleted ? "" : comment.getContent(),
                comment.getCreatedAt().truncatedTo(ChronoUnit.SECONDS),
                comment.getUpdatedAt().truncatedTo(ChronoUnit.SECONDS),
                deleted,
                !deleted && comment.isWrittenBy(memberId));
    }
}
