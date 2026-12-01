package com.booktalk.note.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * 노트 작성 요청 (api-spec.md 6장). 대화방 빠른 메모는 sourceRoomId를 함께 보내고, workId는 그 방의 작품이다.
 * 쪽수·구절은 앞뒤 공백을 빼고, 비면 null로 저장한다. 내 생각은 입력한 그대로 저장한다.
 */
public record NoteCreateRequest(
        @NotNull(message = "책을 선택해 주세요.")
        @Positive(message = "책을 선택해 주세요.")
        Long workId,

        @Size(max = 20, message = "쪽수는 20자 이하입니다.")
        String page,

        @Size(max = 1000, message = "구절은 1,000자 이하입니다.")
        String quote,

        @NotBlank(message = "내 생각을 입력해 주세요.")
        @Size(max = 10000, message = "내 생각은 10,000자 이하입니다.")
        String thought,

        @Positive(message = "대화방을 확인해 주세요.")
        Long sourceRoomId
) {

    public NoteCreateRequest {
        page = NoteText.blankToNull(page);
        quote = NoteText.blankToNull(quote);
    }
}
