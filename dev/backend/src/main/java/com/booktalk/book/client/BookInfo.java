package com.booktalk.book.client;

import java.time.LocalDate;
import java.util.List;

/**
 * 외부 도서 API에서 받은 책 한 권. 카카오 응답 모양과 분리해 두어 다른 API로 바꿔도 서비스는 그대로 둔다
 * (architecture.md 6장). 값은 이미 정리된 상태다: isbn13은 유효한 ISBN13만(없으면 null), -1 가격·빈 문자열은 null.
 */
public record BookInfo(
        String isbn13,
        String title,
        List<String> authors,
        List<String> translators,
        String publisher,
        LocalDate publishedDate,
        String thumbnailUrl,
        String description,
        Integer price,
        Integer salePrice
) {

    public BookInfo {
        authors = authors == null ? List.of() : List.copyOf(authors);
        translators = translators == null ? List.of() : List.copyOf(translators);
    }

    /** 대화방·서재·추천글에 쓸 수 있는 책인가(ISBN13이 있어야 함, api-spec.md 3장 selectable). */
    public boolean selectable() {
        return isbn13 != null;
    }

    public String firstAuthor() {
        return authors.isEmpty() ? null : authors.getFirst();
    }
}
