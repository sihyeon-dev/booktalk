package com.booktalk.post.dto;

import com.booktalk.book.support.ValidIsbn13;
import com.booktalk.post.entity.PostCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 글 작성·수정 요청 (api-spec.md 7장). 수정도 모든 칸을 보낸다.
 * isbn13이 없거나 비었으면 검증을 통과하고, 책추천일 때 BookService가 400 ISBN13_REQUIRED를 돌려준다.
 * 제목은 앞뒤 공백을 빼고 검사·저장하며, 본문은 입력한 그대로 저장한다.
 */
public record PostSaveRequest(
        @NotNull(message = "말머리를 선택해 주세요.")
        PostCategory category,

        @NotBlank(message = "제목을 입력해 주세요.")
        @Size(max = 100, message = "제목은 100자 이하입니다.")
        String title,

        @NotBlank(message = "내용을 입력해 주세요.")
        @Size(max = 10000, message = "내용은 10,000자 이하입니다.")
        String content,

        @ValidIsbn13
        String isbn13
) {

    public PostSaveRequest {
        title = title == null ? null : title.strip();
    }
}
