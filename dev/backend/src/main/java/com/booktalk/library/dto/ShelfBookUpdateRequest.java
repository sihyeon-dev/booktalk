package com.booktalk.library.dto;

import com.booktalk.library.entity.ReadStatus;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 읽기 상태·한줄평·표지 변경 (api-spec.md 5.1). 바꿀 값만 보낸다(null이면 그대로, 한줄평 ""은 지우기). */
public record ShelfBookUpdateRequest(
        ReadStatus readStatus,
        @Size(max = 100, message = "한줄평은 100자 이하입니다.") String oneLineReview,
        @Pattern(regexp = "KAKAO|NONE", message = "표지는 KAKAO·NONE 중 하나입니다.") String coverSource
) {

    public boolean isEmpty() {
        return readStatus == null && oneLineReview == null && coverSource == null;
    }
}
