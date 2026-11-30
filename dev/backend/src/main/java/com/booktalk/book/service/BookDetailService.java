package com.booktalk.book.service;

import com.booktalk.book.client.BookInfo;
import com.booktalk.book.client.BookSearchCondition;
import com.booktalk.book.client.BookSearchPage;
import com.booktalk.book.dto.BookDetailResponse;
import com.booktalk.book.dto.BookSearchItem;
import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;
import com.booktalk.common.response.SliceResponse;
import com.booktalk.library.service.LibraryService;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 책 검색·상세 화면 응답을 만드는 조합 전용 서비스 (architecture.md 4.2 점선, 개발_적용_가이드.md 2장 ⑥ 예외).
 * 아무것도 저장하지 않고, 다른 서비스는 이 서비스를 부르지 않는다(맨 끝).
 *
 * <p>inMyShelf(내 서재에 담은 판본인가)·readerCount(완독한 회원 수)는 서재 데이터라 LibraryService의
 * 조회 메서드를 읽기 전용으로 불러 채운다.
 */
@Service
@RequiredArgsConstructor
// 카카오를 부르므로 트랜잭션을 열지 않는다(BookService.search 설명). DB 조회는 BookService의 짧은 readOnly 트랜잭션에서 한다.
@Transactional(propagation = Propagation.SUPPORTS, readOnly = true)
public class BookDetailService {

    private final BookService bookService;
    private final LibraryService libraryService;

    /** page는 0부터 받아 외부 API의 1부터로 바꾼다(api-spec.md 3장). memberId는 비회원이면 null. */
    public SliceResponse<BookSearchItem> search(String query, String target, String sort, int page, int size,
                                                Long memberId) {
        BookSearchCondition condition = new BookSearchCondition(query.strip(), target, sort, page + 1, size);
        BookSearchPage result = bookService.search(condition);
        // 담은 책 확인은 검색 결과 한 페이지를 한 번에 묻는다. ISBN13이 없는 책은 담을 수 없으므로 뺀다.
        Set<String> shelved = libraryService.findShelvedIsbns(memberId,
                result.items().stream().map(BookInfo::isbn13).filter(Objects::nonNull).toList());
        List<BookSearchItem> items = result.items().stream()
                .map(info -> BookSearchItem.from(info, info.isbn13() != null && shelved.contains(info.isbn13())))
                .toList();
        return new SliceResponse<>(items, page, size, !result.last());
    }

    /** DB에 있으면 DB 값(workId 포함), 없으면 카카오 값(workId null). 둘 다 없으면 404. 저장하지 않는다. */
    public BookDetailResponse getDetail(String isbn13, Long memberId) {
        return bookService.findEdition(isbn13)
                .map(edition -> BookDetailResponse.from(edition,
                        libraryService.countReaders(edition.getWork().getId()),
                        !libraryService.findShelvedIsbns(memberId, List.of(isbn13)).isEmpty()))
                .orElseGet(() -> bookService.lookup(isbn13)
                        .map(BookDetailResponse::notSaved)
                        .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND)));
    }
}
