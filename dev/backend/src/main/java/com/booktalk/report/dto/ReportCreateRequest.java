package com.booktalk.report.dto;

import com.booktalk.report.entity.ReportReason;
import com.booktalk.report.entity.ReportTargetType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * 신고 접수 요청 (api-spec.md 8장). detail은 앞뒤 공백을 빼고, 비면 null로 본다.
 * 기타(ETC)일 때 detail이 비었는지는 서비스가 검사한다(칸 하나가 아니라 두 칸의 관계라서).
 */
public record ReportCreateRequest(
        @NotNull(message = "신고 대상을 확인해 주세요.")
        ReportTargetType targetType,

        @NotNull(message = "신고 대상을 확인해 주세요.")
        @Positive(message = "신고 대상을 확인해 주세요.")
        Long targetId,

        @NotNull(message = "신고 사유를 골라 주세요.")
        ReportReason reason,

        @Size(max = 500, message = "신고 내용은 500자 이하입니다.")
        String detail
) {

    public ReportCreateRequest {
        if (detail != null) {
            detail = detail.strip();
            if (detail.isEmpty()) {
                detail = null;
            }
        }
    }
}
