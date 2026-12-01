package com.booktalk.report.service;

import com.booktalk.chat.repository.ChatRoomRepository;
import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;
import com.booktalk.member.entity.Member;
import com.booktalk.member.service.MemberService;
import com.booktalk.post.entity.Comment;
import com.booktalk.post.entity.Post;
import com.booktalk.post.repository.CommentRepository;
import com.booktalk.post.repository.PostRepository;
import com.booktalk.report.dto.ReportCreateRequest;
import com.booktalk.report.dto.ReportResponse;
import com.booktalk.report.entity.Report;
import com.booktalk.report.entity.ReportReason;
import com.booktalk.report.repository.ReportRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 신고 접수 (api-spec.md 8장, prd.md 4.8). 처리(삭제·폐쇄·반려)는 관리자 기능이 맡는다.
 *
 * <p>대상이 실제로 있는지 확인한다. 지워진 글·댓글이나 없는 방은 404다(쌓여도 처리할 대상이 없으므로).
 * 내 글·댓글은 신고할 수 없다(400). 대화방은 방장도 다른 참여자의 대화를 이유로 신고할 수 있어 막지 않는다.
 * 중복 신고는 먼저 조회하지 않고 DB 유니크 키로 막는다. 두 요청이 동시에 와도 하나만 들어가고 나머지는 409다.
 * post 패키지는 저장소의 기존 조회 메서드만 읽어 쓴다(고치지 않음).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService {

    private static final String REPORT_UNIQUE_KEY = "uk_report_reporter_target";

    private final ReportRepository reportRepository;
    private final MemberService memberService;
    private final ChatRoomRepository roomRepository;
    private final PostRepository postRepository;
    private final CommentRepository commentRepository;

    @Transactional
    public ReportResponse create(Long memberId, ReportCreateRequest request) {
        if (request.reason() == ReportReason.ETC && request.detail() == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "기타 사유는 신고 내용을 입력해 주세요.");
        }
        Member reporter = memberService.getLoginMember(memberId);
        checkTarget(memberId, request);
        try {
            Report report = reportRepository.saveAndFlush(Report.receive(reporter, request.targetType(),
                    request.targetId(), request.reason(), request.detail()));
            return ReportResponse.from(report);
        } catch (DataIntegrityViolationException e) {
            if (String.valueOf(e.getMostSpecificCause().getMessage()).contains(REPORT_UNIQUE_KEY)) {
                throw new BusinessException(ErrorCode.ALREADY_REPORTED);
            }
            throw e;
        }
    }

    private void checkTarget(Long memberId, ReportCreateRequest request) {
        Long targetId = request.targetId();
        switch (request.targetType()) {
            case ROOM -> {
                if (!roomRepository.existsById(targetId)) {
                    throw notFound();
                }
            }
            case POST -> {
                Post post = postRepository.findByIdAndDeletedAtIsNull(targetId).orElseThrow(this::notFound);
                if (post.isWrittenBy(memberId)) {
                    throw selfReport();
                }
            }
            case COMMENT -> {
                Comment comment = commentRepository.findActive(targetId).orElseThrow(this::notFound);
                if (comment.isWrittenBy(memberId)) {
                    throw selfReport();
                }
            }
        }
    }

    private BusinessException notFound() {
        return new BusinessException(ErrorCode.NOT_FOUND);
    }

    private BusinessException selfReport() {
        return new BusinessException(ErrorCode.INVALID_INPUT, "내가 쓴 글과 댓글은 신고할 수 없습니다.");
    }
}
