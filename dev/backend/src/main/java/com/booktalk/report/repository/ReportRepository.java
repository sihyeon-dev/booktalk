package com.booktalk.report.repository;

import com.booktalk.member.entity.Member;
import com.booktalk.report.entity.Report;
import com.booktalk.report.entity.ReportStatus;
import com.booktalk.report.entity.ReportTargetType;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReportRepository extends JpaRepository<Report, Long> {

    String ADMIN_WHERE = "where r.status = :status and (:targetType is null or r.targetType = :targetType)";

    /** 관리자 신고 목록 (api-spec.md 9장). 처리 대기는 오래된 것부터 보는 편이 낫지만, 표 기준을 하나로 두려고 최신순. */
    @Query(value = "select r from Report r join fetch r.reporter left join fetch r.processedBy "
            + ADMIN_WHERE + " order by r.id desc",
            countQuery = "select count(r) from Report r " + ADMIN_WHERE)
    Page<Report> findForAdmin(@Param("status") ReportStatus status,
                              @Param("targetType") ReportTargetType targetType, Pageable pageable);

    /** 같은 대상에 들어온 신고 수(상태 무관). 목록 한 페이지의 대상 id를 모아 한 번에 센다. */
    @Query("""
            select new com.booktalk.report.repository.TargetCount(r.targetType, r.targetId, count(r))
            from Report r
            where r.targetId in :targetIds
            group by r.targetType, r.targetId
            """)
    List<TargetCount> countByTargets(@Param("targetIds") Collection<Long> targetIds);

    /** 대상을 지우거나 폐쇄했을 때 그 대상의 대기 중 신고를 모두 처리 완료로 (prd.md 4.8). 바뀐 건수를 돌려준다. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Report r set r.status = com.booktalk.report.entity.ReportStatus.RESOLVED,
                   r.processedBy = :admin, r.processedAt = :now
            where r.targetType = :targetType and r.targetId = :targetId
              and r.status = com.booktalk.report.entity.ReportStatus.PENDING
            """)
    int resolvePending(@Param("targetType") ReportTargetType targetType, @Param("targetId") Long targetId,
                       @Param("admin") Member admin, @Param("now") LocalDateTime now);
}
