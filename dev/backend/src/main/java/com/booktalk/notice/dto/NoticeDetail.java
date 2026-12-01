package com.booktalk.notice.dto;

import com.booktalk.notice.entity.Notice;
import com.booktalk.notice.entity.NoticeDisplay;
import java.time.LocalDateTime;

/** 공지 상세 (api-spec.md 8장). 작성 관리자는 화면에 "관리자"로만 보이므로 내보내지 않는다. */
public record NoticeDetail(Long noticeId, String title, String content, NoticeDisplay display,
                           LocalDateTime createdAt, LocalDateTime updatedAt) {

    public static NoticeDetail from(Notice notice) {
        return new NoticeDetail(notice.getId(), notice.getTitle(), notice.getContent(), notice.getDisplay(),
                notice.getCreatedAt(), notice.getUpdatedAt());
    }
}
