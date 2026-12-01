package com.booktalk.notice.controller;

import com.booktalk.common.response.PageResponse;
import com.booktalk.notice.dto.NoticeDetail;
import com.booktalk.notice.dto.NoticeSummary;
import com.booktalk.notice.entity.NoticeDisplay;
import com.booktalk.notice.service.NoticeService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 공지 조회 API (api-spec.md 8장). 누구나(SecurityConfig PUBLIC_GET의 /api/notices/**). */
@RestController
@RequestMapping("/api/notices")
@RequiredArgsConstructor
public class NoticeController {

    private final NoticeService noticeService;

    @GetMapping
    public ResponseEntity<PageResponse<NoticeSummary>> list(
            @RequestParam(required = false) NoticeDisplay display,
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "page는 0~100000입니다.")
            @Max(value = 100000, message = "page는 0~100000입니다.")
            int page,
            @RequestParam(defaultValue = "15")
            @Min(value = 1, message = "size는 1~50입니다.")
            @Max(value = 50, message = "size는 1~50입니다.")
            int size) {
        return ResponseEntity.ok(noticeService.getNotices(display, page, size));
    }

    @GetMapping("/{noticeId}")
    public ResponseEntity<NoticeDetail> detail(@PathVariable Long noticeId) {
        return ResponseEntity.ok(noticeService.getNotice(noticeId));
    }
}
