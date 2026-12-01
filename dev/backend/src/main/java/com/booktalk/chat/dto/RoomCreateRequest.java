package com.booktalk.chat.dto;

import com.booktalk.book.support.ValidIsbn13;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 대화방 개설 (api-spec.md 4.1). 책은 isbn13만 받는다(api-spec.md 1.5).
 * 길이·개수 규칙(2026-12-01, 제안): 제목 1~30자, 태그 최대 3개·각 1~10자(공백 불가, 앞의 # 하나는 허용하고 서버가 뗌),
 * 최대 인원 2~100명(생략하면 30). isbn13이 비어 있으면 서비스가 ISBN13_REQUIRED로 알린다.
 */
public record RoomCreateRequest(
        @ValidIsbn13
        String isbn13,

        @NotBlank(message = "방 제목을 입력해 주세요.")
        @Size(max = MAX_TITLE_LENGTH, message = "방 제목은 30자 이하입니다.")
        String title,

        @Size(max = MAX_TAGS, message = "태그는 최대 3개입니다.")
        List<@NotBlank(message = "빈 태그는 넣을 수 없습니다.")
             @Pattern(regexp = "^#?[^\\s#]{1,10}$", message = "태그는 공백·# 없이 10자 이하입니다.")
             String> tags,

        @Min(value = MIN_MEMBERS, message = "최대 인원은 2~100명입니다.")
        @Max(value = MAX_MEMBERS, message = "최대 인원은 2~100명입니다.")
        Integer maxMembers
) {

    public static final int MAX_TITLE_LENGTH = 30;
    public static final int MAX_TAGS = 3;
    public static final int MIN_MEMBERS = 2;
    public static final int MAX_MEMBERS = 100;
    public static final int DEFAULT_MAX_MEMBERS = 30;
}
