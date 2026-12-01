package com.booktalk.admin.dto;

import com.booktalk.report.entity.Report;
import com.booktalk.report.entity.ReportReason;
import com.booktalk.report.entity.ReportStatus;
import com.booktalk.report.entity.ReportTargetType;
import java.time.LocalDateTime;

/**
 * 관리자 신고 표의 한 줄 (api-spec.md 9장). 대상 요약(target)과 같은 대상에 들어온 신고 수(sameTargetCount)를 함께 준다.
 * 대상이 DB에서 사라졌으면 target은 null이다(대화방·글·댓글은 지우지 않으므로 보통은 없다).
 */
public record AdminReportItem(Long reportId, ReportTargetType targetType, Long targetId, TargetSummary target,
                              long sameTargetCount, ReportReason reason, String detail, ReportStatus status,
                              String reporterNickname, LocalDateTime createdAt,
                              String processedByNickname, LocalDateTime processedAt) {

    /**
     * 신고 대상 요약. text는 방 제목·글 제목·댓글 내용, writerNickname은 방장·작성자.
     * state는 대상의 지금 상태(방: OPEN·ENDED·CLOSED, 글·댓글: ACTIVE·DELETED), postId는 댓글이 달린 글(글이면 자기 id).
     */
    public record TargetSummary(String text, String writerNickname, String state, Long postId) {
    }

    public static AdminReportItem of(Report report, TargetSummary target, long sameTargetCount) {
        return new AdminReportItem(report.getId(), report.getTargetType(), report.getTargetId(), target,
                sameTargetCount, report.getReason(), report.getDetail(), report.getStatus(),
                report.getReporter().getNickname(), report.getCreatedAt(),
                report.getProcessedBy() == null ? null : report.getProcessedBy().getNickname(),
                report.getProcessedAt());
    }
}
