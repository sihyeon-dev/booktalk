package com.booktalk.note.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 노트 수정 요청 (api-spec.md 6장). 수정도 세 칸을 모두 보낸다(빈 칸은 지운 것으로 본다).
 * 책과 출처 대화방은 바꾸지 않는다.
 */
public record NoteUpdateRequest(
        @Size(max = 20, message = "쪽수는 20자 이하입니다.")
        String page,

        @Size(max = 1000, message = "구절은 1,000자 이하입니다.")
        String quote,

        @NotBlank(message = "내 생각을 입력해 주세요.")
        @Size(max = 10000, message = "내 생각은 10,000자 이하입니다.")
        String thought
) {

    public NoteUpdateRequest {
        page = NoteText.blankToNull(page);
        quote = NoteText.blankToNull(quote);
    }
}
