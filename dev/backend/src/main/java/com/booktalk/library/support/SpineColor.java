package com.booktalk.library.support;

import com.booktalk.book.entity.Edition;
import java.util.List;

/**
 * 책등 색 (design-system.md 4장 "책등 색 배정"): 판본 ISBN13을 숫자로 보고 ISBN13 % 8 + 1번 색.
 * 값은 프론트 tokens.css의 spine-1~8과 같다. 서재에 담을 때 shelf_book.spine_color에 저장한다.
 */
public final class SpineColor {

    private static final List<String> COLORS = List.of(
            "#2E4A6B", "#7A2E3A", "#2F5D50", "#C9A24A", "#D9CBB0", "#4B3F6B", "#A4512F", "#8FA7A0");

    private SpineColor() {
    }

    /** 판본의 책등 색. ISBN13이 없는 사진 책(shelf-3d.md 5.2)은 작품 키로 고른다. */
    public static String of(Edition edition) {
        return edition.getIsbn13() != null ? of(edition.getIsbn13())
                : COLORS.get(Math.floorMod(edition.getWork().getWorkKey().hashCode(), COLORS.size()));
    }

    /** isbn13은 저장된 판본의 값(유효한 13자리 숫자)이다. */
    public static String of(String isbn13) {
        return COLORS.get((int) (Long.parseLong(isbn13) % COLORS.size()));
    }
}
