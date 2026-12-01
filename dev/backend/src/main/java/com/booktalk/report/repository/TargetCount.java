package com.booktalk.report.repository;

import com.booktalk.report.entity.ReportTargetType;

/** 신고 대상별 신고 수. */
public record TargetCount(ReportTargetType targetType, Long targetId, long count) {
}
