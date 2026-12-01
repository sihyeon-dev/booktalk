package com.booktalk.notice.dto;

import com.booktalk.notice.entity.Notice;
import com.booktalk.notice.entity.NoticeDisplay;
import java.time.LocalDateTime;

/** 공지 목록 한 줄 (api-spec.md 8장). 본문은 상세에서만 준다(목록은 제목만 보여 줌). */
public record NoticeSummary(Long noticeId, String title, NoticeDisplay display, LocalDateTime createdAt) {

    public static NoticeSummary from(Notice notice) {
        return new NoticeSummary(notice.getId(), notice.getTitle(), notice.getDisplay(), notice.getCreatedAt());
    }
}
