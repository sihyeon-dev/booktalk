package com.booktalk.book.dto;

import com.booktalk.book.client.BookInfo;
import java.time.LocalDate;
import java.util.List;

/** 책 검색 결과 한 항목 (api-spec.md 3장). isbn13이 없으면 null이고 selectable은 false. */
public record BookSearchItem(
        String isbn13,
        String title,
        List<String> authors,
        List<String> translators,
        String publisher,
        LocalDate publishedDate,
        String thumbnailUrl,
        String description,
        boolean selectable,
        boolean inMyShelf
) {

    public static BookSearchItem from(BookInfo info, boolean inMyShelf) {
        return new BookSearchItem(info.isbn13(), info.title(), info.authors(), info.translators(),
                info.publisher(), info.publishedDate(), info.thumbnailUrl(), info.description(),
                info.selectable(), inMyShelf);
    }
}
