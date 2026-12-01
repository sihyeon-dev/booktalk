package com.booktalk.admin.service;

import com.booktalk.admin.repository.AdminCommentRepository;
import com.booktalk.admin.repository.AdminPostRepository;
import com.booktalk.chat.service.ChatRoomService;
import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;
import com.booktalk.member.entity.Member;
import com.booktalk.member.service.MemberService;
import com.booktalk.post.entity.Comment;
import com.booktalk.report.entity.Report;
import com.booktalk.report.entity.ReportTargetType;
import com.booktalk.report.repository.ReportRepository;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관리자 행위 (api-spec.md 9장, prd.md 4.8): 글·댓글 삭제, 대화방 폐쇄, 신고 처리·반려.
 * 대상 삭제·폐쇄와 "그 대상의 대기 중 신고를 모두 처리 완료"를 한 트랜잭션으로 묶는다. 그래서 post·chat이 report를
 * 부르지 않고 admin이 셋을 조합한다(순환 의존 방지, architecture.md 4.2). 관리자 행위는 모두 여기서 로그로 남긴다
 * (개발_적용_가이드.md 7장).
 *
 * <p>이미 지운 글·댓글, 이미 폐쇄한 방을 다시 지우거나 폐쇄해도 실패하지 않는다. 대상 상태는 그대로 두고 남은
 * 대기 중 신고만 처리 완료로 바꾼다. 신고가 여러 건 쌓인 대상을 처리하거나 두 관리자가 같은 대상을 동시에
 * 처리할 때 한쪽이 오류를 보지 않게 하려는 것이다. 없는 대상은 404, 처리 대기가 아닌 신고를 다시 처리하면 400이다.
 *
 * <p>갱신 쿼리는 실행 뒤 영속성 컨텍스트를 비우므로(clearAutomatically), 엔티티를 고치는 반려는 갱신 쿼리와 섞지 않고
 * 신고 일괄 처리는 갱신 쿼리로만 한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class AdminActionService {

    private final AdminPostRepository postRepository;
    private final AdminCommentRepository commentRepository;
    private final ReportRepository reportRepository;
    private final ChatRoomService chatRoomService;
    private final MemberService memberService;

    public void deletePost(Long postId, Long adminId) {
        Member admin = memberService.getLoginMember(adminId);
        boolean deleted = removePost(postId);
        int resolved = resolve(ReportTargetType.POST, postId, admin);
        log.info("관리자 글 삭제 adminId={} postId={} deleted={} resolvedReports={}", adminId, postId, deleted, resolved);
    }

    public void deleteComment(Long commentId, Long adminId) {
        Member admin = memberService.getLoginMember(adminId);
        boolean deleted = removeComment(commentId);
        int resolved = resolve(ReportTargetType.COMMENT, commentId, admin);
        log.info("관리자 댓글 삭제 adminId={} commentId={} deleted={} resolvedReports={}",
                adminId, commentId, deleted, resolved);
    }

    public void closeRoom(Long roomId, Long adminId) {
        Member admin = memberService.getLoginMember(adminId);
        boolean closed = chatRoomService.closeByAdmin(roomId);
        int resolved = resolve(ReportTargetType.ROOM, roomId, admin);
        log.info("관리자 방 폐쇄 adminId={} roomId={} closed={} resolvedReports={}", adminId, roomId, closed, resolved);
    }

    /** 신고 처리: 대상을 지우거나 폐쇄하고, 같은 대상 신고를 모두 처리 완료로. */
    public void resolveReport(Long reportId, Long adminId) {
        Member admin = memberService.getLoginMember(adminId);
        Report report = findPending(reportId);
        ReportTargetType type = report.getTargetType();
        Long targetId = report.getTargetId();
        boolean changed = switch (type) {
            case POST -> removePost(targetId);
            case COMMENT -> removeComment(targetId);
            case ROOM -> chatRoomService.closeByAdmin(targetId);
        };
        int resolved = resolve(type, targetId, admin);
        log.info("관리자 신고 처리 adminId={} reportId={} target={}:{} changed={} resolvedReports={}",
                adminId, reportId, type, targetId, changed, resolved);
    }

    /** 신고 반려: 이 신고 한 건만. 대상은 그대로 둔다. */
    public void rejectReport(Long reportId, Long adminId) {
        Member admin = memberService.getLoginMember(adminId);
        Report report = findPending(reportId);
        report.reject(admin);
        log.info("관리자 신고 반려 adminId={} reportId={} target={}:{}",
                adminId, reportId, report.getTargetType(), report.getTargetId());
    }

    // ===== 내부 =====

    private Report findPending(Long reportId) {
        Report report = reportRepository.findById(reportId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (!report.isPending()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "이미 처리된 신고입니다.");
        }
        return report;
    }

    /** 지웠으면 true, 이미 지운 글이면 false. 없는 글이면 404. */
    private boolean removePost(Long postId) {
        if (postRepository.findById(postId).isEmpty()) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        return postRepository.softDelete(postId, LocalDateTime.now()) == 1;
    }

    /**
     * 지웠으면 true, 이미 지운 댓글이면 false. 본인 삭제(PostService.deleteComment)와 같은 순서로 글 행을 먼저 잠가
     * 두 삭제가 겹쳐도 교착 상태가 나지 않게 한다. 글이 이미 지워졌으면 댓글 수 감소는 0건이며 그대로 둔다.
     * 그 사이 다른 쪽이 먼저 댓글을 지웠으면(0건) 줄인 댓글 수를 되돌리도록 오류로 롤백한다.
     */
    private boolean removeComment(Long commentId) {
        Comment comment = commentRepository.findWithPost(commentId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (comment.isDeleted()) {
            return false;
        }
        int decreased = postRepository.decreaseCommentCount(comment.getPost().getId());
        if (commentRepository.softDelete(commentId, LocalDateTime.now()) == 0) {
            if (decreased == 1) {
                throw new BusinessException(ErrorCode.INVALID_INPUT, "이미 삭제된 댓글입니다. 다시 시도해 주세요.");
            }
            return false;
        }
        return true;
    }

    private int resolve(ReportTargetType type, Long targetId, Member admin) {
        return reportRepository.resolvePending(type, targetId, admin, LocalDateTime.now());
    }
}
