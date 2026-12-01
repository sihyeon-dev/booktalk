package com.booktalk.report.entity;

/** 신고 대상 종류 (db-design.md report.target_type). target_id가 가리키는 테이블을 정한다. */
public enum ReportTargetType {
    ROOM,
    POST,
    COMMENT
}
