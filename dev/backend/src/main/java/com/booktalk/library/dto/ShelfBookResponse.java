package com.booktalk.library.dto;

import com.booktalk.book.entity.Edition;
import com.booktalk.library.entity.CoverSource;
import com.booktalk.library.entity.ReadStatus;
import com.booktalk.library.entity.ShelfBook;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDate;

/**
 * 서재 책 한 권 (api-spec.md 5.1). unlocked는 담기·변경에서 완독이 기록된 응답에만 붙고, 그 밖에는 칸이 없다.
 */
public record ShelfBookResponse(
        Long shelfBookId,
        Book book,
        ReadStatus readStatus,
        int readCount,
        LocalDate lastFinishedDate,
        String oneLineReview,
        String spineColor,
        CoverSource coverSource,
        String coverUrl,
        int sortOrder,
        @JsonInclude(JsonInclude.Include.NON_NULL) UnlockedResponse unlocked
) {

    /** 담은 판본의 제목·첫 번째 저자 */
    public record Book(Long workId, String isbn13, String title, String author) {

        static Book from(Edition edition) {
            return new Book(edition.getWork().getId(), edition.getIsbn13(), edition.getTitle(),
                    edition.authorList().stream().findFirst().orElse(null));
        }
    }

    public static ShelfBookResponse from(ShelfBook shelfBook) {
        return from(shelfBook, null);
    }

    public static ShelfBookResponse from(ShelfBook shelfBook, UnlockedResponse unlocked) {
        return new ShelfBookResponse(shelfBook.getId(), Book.from(shelfBook.getEdition()), shelfBook.getReadStatus(),
                shelfBook.getReadCount(), shelfBook.getLastFinishedDate(), shelfBook.getOneLineReview(),
                shelfBook.getSpineColor(), shelfBook.getCoverSource(), shelfBook.getCoverUrl(),
                shelfBook.getSortOrder(), unlocked);
    }
}
