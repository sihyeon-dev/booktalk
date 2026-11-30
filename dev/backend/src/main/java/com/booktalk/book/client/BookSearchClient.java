package com.booktalk.book.client;

import java.util.Optional;

/**
 * 외부 도서 검색 API (개발_적용_가이드.md 2장 ③, architecture.md 6장). 지금 구현은 카카오 하나다.
 * 호출이 실패하면 BusinessException(BOOK_API_ERROR)을 던진다.
 */
public interface BookSearchClient {

    BookSearchPage search(BookSearchCondition condition);

    /** ISBN13이 정확히 같은 책. 없으면 빈 값. */
    Optional<BookInfo> findByIsbn13(String isbn13);
}
