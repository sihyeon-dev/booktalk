package com.booktalk.notice.service;

import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;
import com.booktalk.common.response.PageResponse;
import com.booktalk.notice.dto.NoticeDetail;
import com.booktalk.notice.dto.NoticeSummary;
import com.booktalk.notice.entity.NoticeDisplay;
import com.booktalk.notice.repository.NoticeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 공지 조회 (api-spec.md 8장). 누구나 본다. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NoticeService {

    private final NoticeRepository noticeRepository;

    /** display가 없으면 전체, HOME·COMMUNITY면 그 위치 + BOTH. 최신순 페이지 번호 방식. */
    public PageResponse<NoticeSummary> getNotices(NoticeDisplay display, int page, int size) {
        NoticeDisplay where = display == null ? NoticeDisplay.BOTH : display;
        return PageResponse.from(noticeRepository.findShown(where.shownHere(), PageRequest.of(page, size)),
                NoticeSummary::from);
    }

    public NoticeDetail getNotice(Long noticeId) {
        return noticeRepository.findById(noticeId)
                .map(NoticeDetail::from)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }
}
