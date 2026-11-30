package com.booktalk.library.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.booktalk.library.support.ShelfProperties;
import com.booktalk.library.support.SpineColor;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 서재 성장 단계 경계값(prd.md 4.4)과 책등 색 배정(design-system.md 4장) */
class ShelfStageTest {

    private static final List<Integer> THRESHOLDS = List.of(6, 21);

    @Test
    void 읽은_권수_5까지는_책상_6부터_작은_책장_21부터_도서관() {
        assertThat(ShelfStage.of(0, THRESHOLDS)).isEqualTo(ShelfStage.DESK);
        assertThat(ShelfStage.of(5, THRESHOLDS)).isEqualTo(ShelfStage.DESK);
        assertThat(ShelfStage.of(6, THRESHOLDS)).isEqualTo(ShelfStage.SMALL_SHELF);
        assertThat(ShelfStage.of(20, THRESHOLDS)).isEqualTo(ShelfStage.SMALL_SHELF);
        assertThat(ShelfStage.of(21, THRESHOLDS)).isEqualTo(ShelfStage.LIBRARY);
    }

    @Test
    void 다음_단계와_필요한_권수() {
        assertThat(ShelfStage.DESK.next()).isEqualTo(ShelfStage.SMALL_SHELF);
        assertThat(ShelfStage.SMALL_SHELF.next().requiredReadCount(THRESHOLDS)).isEqualTo(21);
        assertThat(ShelfStage.LIBRARY.next()).isNull();
    }

    @Test
    void 경계값_설정이_틀리면_시작하지_않는다() {
        assertThatThrownBy(() -> new ShelfProperties(List.of(21, 6))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ShelfProperties(List.of(6))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ShelfProperties(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 책등_색은_ISBN13을_8로_나눈_나머지로_정한다() {
        // 9788932917245 % 8 = 5 → 6번 색 (프론트 bookFormat.spineColor와 같은 식)
        assertThat(9788932917245L % 8).isEqualTo(5);
        assertThat(SpineColor.of("9788932917245")).isEqualTo("#4B3F6B");
    }
}
