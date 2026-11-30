package com.booktalk.library.entity;

import java.util.List;

/**
 * 서재 성장 단계 (prd.md 4.4): 책상 → 작은 책장 → 도서관. 최고 읽은 권수(bookshelf.max_read_count)로 계산하므로
 * 내려가지 않는다. 경계값은 서버 설정(booktalk.shelf.stage-thresholds, 기본 6·21)이다.
 */
public enum ShelfStage {
    DESK, SMALL_SHELF, LIBRARY;

    /** @param thresholds 작은 책장·도서관이 되는 읽은 권수 (오름차순 2개) */
    public static ShelfStage of(int readCount, List<Integer> thresholds) {
        ShelfStage stage = DESK;
        for (ShelfStage candidate : values()) {
            if (readCount >= candidate.requiredReadCount(thresholds)) {
                stage = candidate;
            }
        }
        return stage;
    }

    /** 이 단계가 되는 데 필요한 읽은 권수 */
    public int requiredReadCount(List<Integer> thresholds) {
        return this == DESK ? 0 : thresholds.get(ordinal() - 1);
    }

    /** 다음 단계. 마지막 단계면 null */
    public ShelfStage next() {
        return this == LIBRARY ? null : values()[ordinal() + 1];
    }
}
