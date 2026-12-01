package com.booktalk.report.dto;

import com.booktalk.report.entity.Report;
import com.booktalk.report.entity.ReportReason;
import com.booktalk.report.entity.ReportStatus;
import com.booktalk.report.entity.ReportTargetType;
import java.time.LocalDateTime;

/** 접수된 신고 한 건 (api-spec.md 8장). 신고한 사람에게 접수 결과만 돌려준다. */
public record ReportResponse(
        Long reportId,
        ReportTargetType targetType,
        Long targetId,
        ReportReason reason,
        ReportStatus status,
        LocalDateTime createdAt
) {

    public static ReportResponse from(Report report) {
        return new ReportResponse(report.getId(), report.getTargetType(), report.getTargetId(),
                report.getReason(), report.getStatus(), report.getCreatedAt());
    }
}
