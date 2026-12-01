package com.booktalk.admin.dto;

import com.booktalk.notice.entity.NoticeDisplay;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 관리자 공지 작성·수정 요청 (api-spec.md 9장). 수정도 세 칸을 모두 받는다(화면 폼이 늘 전체를 보냄).
 * 제목·본문은 앞뒤 공백을 빼고 검사한다. 제목 100자는 notice.title 칼럼 길이, 본문 10,000자는 게시글과 같은 한도다.
 */
public record AdminNoticeRequest(
        @NotBlank(message = "제목을 입력해 주세요.")
        @Size(max = 100, message = "제목은 100자 이하입니다.")
        String title,

        @NotBlank(message = "내용을 입력해 주세요.")
        @Size(max = 10000, message = "내용은 10,000자 이하입니다.")
        String content,

        @NotNull(message = "노출 위치를 골라 주세요.")
        NoticeDisplay display
) {

    public AdminNoticeRequest {
        title = title == null ? null : title.strip();
        content = content == null ? null : content.strip();
    }
}
