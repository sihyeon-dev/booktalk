package com.booktalk.chat.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 방 설정 변경 (api-spec.md 4.1). 바꿀 값만 보내고, 보내지 않은(null) 값은 그대로 둔다.
 * tags를 보내면 통째로 바꾼다(빈 배열이면 모두 지움). 규칙은 개설(RoomCreateRequest)과 같다.
 */
public record RoomUpdateRequest(
        @Pattern(regexp = "(?s).*\\S.*", message = "방 제목을 입력해 주세요.")
        @Size(max = RoomCreateRequest.MAX_TITLE_LENGTH, message = "방 제목은 30자 이하입니다.")
        String title,

        @Size(max = RoomCreateRequest.MAX_TAGS, message = "태그는 최대 3개입니다.")
        List<@NotBlank(message = "빈 태그는 넣을 수 없습니다.")
             @Pattern(regexp = "^#?[^\\s#]{1,10}$", message = "태그는 공백·# 없이 10자 이하입니다.")
             String> tags,

        @Min(value = RoomCreateRequest.MIN_MEMBERS, message = "최대 인원은 2~100명입니다.")
        @Max(value = RoomCreateRequest.MAX_MEMBERS, message = "최대 인원은 2~100명입니다.")
        Integer maxMembers
) {
}
