package com.booktalk.admin.service;

import com.booktalk.admin.dto.AdminNoticeRequest;
import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;
import com.booktalk.member.entity.Member;
import com.booktalk.member.service.MemberService;
import com.booktalk.notice.dto.NoticeDetail;
import com.booktalk.notice.entity.Notice;
import com.booktalk.notice.repository.NoticeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관리자 공지 관리 (api-spec.md 9장, prd.md 4.8): 작성·수정·삭제. 조회는 누구나 쓰는 NoticeService(8장)를 그대로 쓴다.
 * 관리자 행위를 admin 서비스에 모으는 규칙(9장)에 맞춰 여기 두고, admin → notice 한 방향으로만 의존한다.
 * notice 테이블에 deleted_at이 없으므로 삭제는 행을 실제로 지운다. 관리자 행위는 모두 로그로 남긴다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class AdminNoticeService {

    private final NoticeRepository noticeRepository;
    private final MemberService memberService;

    public NoticeDetail create(AdminNoticeRequest request, Long adminId) {
        Member admin = memberService.getLoginMember(adminId);
        Notice notice = noticeRepository.saveAndFlush(
                Notice.write(admin, request.title(), request.content(), request.display()));
        log.info("관리자 공지 작성 adminId={} noticeId={} display={}", adminId, notice.getId(), notice.getDisplay());
        return NoticeDetail.from(notice);
    }

    /** updatedAt(@LastModifiedDate)은 flush 때 채워지므로 flush한 뒤 응답을 만든다. */
    public NoticeDetail update(Long noticeId, AdminNoticeRequest request, Long adminId) {
        Notice notice = find(noticeId);
        notice.update(request.title(), request.content(), request.display());
        noticeRepository.flush();
        log.info("관리자 공지 수정 adminId={} noticeId={} display={}", adminId, noticeId, notice.getDisplay());
        return NoticeDetail.from(notice);
    }

    public void delete(Long noticeId, Long adminId) {
        noticeRepository.delete(find(noticeId));
        log.info("관리자 공지 삭제 adminId={} noticeId={}", adminId, noticeId);
    }

    private Notice find(Long noticeId) {
        return noticeRepository.findById(noticeId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }
}
