package com.booktalk.library.support;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** booktalk.shelf.* 설정. stageThresholds: 작은 책장·도서관이 되는 읽은 권수 (prd.md 4.4) */
@ConfigurationProperties("booktalk.shelf")
public record ShelfProperties(List<Integer> stageThresholds) {

    public ShelfProperties {
        if (stageThresholds == null || stageThresholds.size() != 2
                || stageThresholds.get(0) < 1 || stageThresholds.get(1) <= stageThresholds.get(0)) {
            throw new IllegalArgumentException(
                    "booktalk.shelf.stage-thresholds는 1 이상의 오름차순 값 2개여야 합니다: " + stageThresholds);
        }
    }
}
