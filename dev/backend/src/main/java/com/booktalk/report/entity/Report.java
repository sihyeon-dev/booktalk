package com.booktalk.report.entity;

import com.booktalk.common.entity.BaseCreatedEntity;
import com.booktalk.member.entity.Member;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * report 테이블 (db-design.md 4장). 대상은 종류가 여럿이라 FK 없이 (target_type, target_id)로 가리킨다.
 * 같은 회원이 같은 대상을 두 번 신고하지 못하게 DB 유니크 키 uk_report_reporter_target이 막는다.
 * 처리 칼럼(processed_by, processed_at)은 관리자 신고 처리에서 채운다.
 */
@Getter
@Entity
@Table(name = "report")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Report extends BaseCreatedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reporter_id", nullable = false, updatable = false)
    private Member reporter;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 20, updatable = false)
    private ReportTargetType targetType;

    @Column(name = "target_id", nullable = false, updatable = false)
    private Long targetId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private ReportReason reason;

    /** 기타 사유의 내용. 다른 사유에서도 적었으면 남긴다. 없으면 null */
    @Column(length = 500, updatable = false)
    private String detail;

    /** JPA가 칼럼 값을 직접 넣으므로 DB 기본값(PENDING)에 기대지 않고 여기서 채운다. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReportStatus status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "processed_by")
    private Member processedBy;

    @Column(name = "processed_at")
    private LocalDateTime processedAt;

    private Report(Member reporter, ReportTargetType targetType, Long targetId, ReportReason reason, String detail) {
        this.reporter = reporter;
        this.targetType = targetType;
        this.targetId = targetId;
        this.reason = reason;
        this.detail = detail;
        this.status = ReportStatus.PENDING;
    }

    public static Report receive(Member reporter, ReportTargetType targetType, Long targetId,
                                 ReportReason reason, String detail) {
        return new Report(reporter, targetType, targetId, reason, detail);
    }

    public boolean isPending() {
        return status == ReportStatus.PENDING;
    }

    /** 관리자 반려. 이 신고 한 건만 바뀐다(같은 대상의 다른 신고는 그대로). */
    public void reject(Member admin) {
        this.status = ReportStatus.REJECTED;
        this.processedBy = admin;
        this.processedAt = LocalDateTime.now();
    }
}
