package com.booktalk.report.entity;

/** 신고 사유 (prd.md 4.8 신고 팝업). ETC는 내용(detail)이 필수다. */
public enum ReportReason {
    /** 스팸·광고 */
    SPAM,
    /** 욕설·비하·혐오 */
    ABUSE,
    /** 음란·부적절한 내용 */
    OBSCENE,
    /** 책과 관계없는 내용 */
    OFF_TOPIC,
    /** 기타 */
    ETC
}
