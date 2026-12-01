package com.booktalk.report.entity;

/** 신고 처리 상태 (db-design.md report.status). 처리(RESOLVED·REJECTED)는 관리자 기능에서 한다. */
public enum ReportStatus {
    PENDING,
    RESOLVED,
    REJECTED
}
