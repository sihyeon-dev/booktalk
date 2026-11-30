package com.booktalk.post.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 댓글 작성·수정 요청. 앞뒤 공백을 빼고 검사·저장한다. */
public record CommentRequest(
        @NotBlank(message = "댓글 내용을 입력해 주세요.")
        @Size(max = 500, message = "댓글은 500자 이하입니다.")
        String content
) {

    public CommentRequest {
        content = content == null ? null : content.strip();
    }
}
