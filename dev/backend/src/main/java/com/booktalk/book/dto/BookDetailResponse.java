package com.booktalk.book.dto;

import com.booktalk.book.client.BookInfo;
import com.booktalk.book.entity.Edition;
import java.time.LocalDate;
import java.util.List;

/**
 * 책 상세 (api-spec.md 3장). 우리 DB에 저장된 판본이면 workId가 있고, 아직 저장되지 않은 책이면
 * 카카오 값으로 채우고 workId는 null, readerCount는 0이다.
 */
public record BookDetailResponse(
        String isbn13,
        String title,
        List<String> authors,
        List<String> translators,
        String publisher,
        LocalDate publishedDate,
        String thumbnailUrl,
        String description,
        Integer price,
        Integer salePrice,
        Long workId,
        long readerCount,
        boolean inMyShelf
) {

    public static BookDetailResponse from(Edition edition, long readerCount, boolean inMyShelf) {
        return new BookDetailResponse(edition.getIsbn13(), edition.getTitle(), edition.authorList(),
                edition.translatorList(), edition.getPublisher(), edition.getPublishedDate(),
                edition.getThumbnailUrl(), edition.getDescription(), edition.getPrice(), edition.getSalePrice(),
                edition.getWork().getId(), readerCount, inMyShelf);
    }

    public static BookDetailResponse notSaved(BookInfo info) {
        return new BookDetailResponse(info.isbn13(), info.title(), info.authors(), info.translators(),
                info.publisher(), info.publishedDate(), info.thumbnailUrl(), info.description(),
                info.price(), info.salePrice(), null, 0, false);
    }
}
