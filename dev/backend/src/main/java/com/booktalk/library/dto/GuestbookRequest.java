package com.booktalk.library.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 방명록 작성 요청 (api-spec.md 5.2). 앞뒤 공백을 빼고 검사·저장한다. */
public record GuestbookRequest(
        @NotBlank(message = "방명록 내용을 입력해 주세요.")
        @Size(max = 300, message = "방명록은 300자 이하입니다.")
        String content
) {

    public GuestbookRequest {
        content = content == null ? null : content.strip();
    }
}
