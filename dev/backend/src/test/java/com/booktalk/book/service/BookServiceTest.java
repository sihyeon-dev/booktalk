package com.booktalk.book.service;

import static com.booktalk.book.BookFixtures.book;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.booktalk.book.client.BookInfo;
import com.booktalk.book.client.BookSearchClient;
import com.booktalk.book.entity.Edition;
import com.booktalk.book.entity.Work;
import com.booktalk.book.repository.EditionRepository;
import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

/** ISBN13으로 판본 찾기, 없으면 카카오 조회 후 저장 (api-spec.md 1.5). 카카오·DB는 목으로 대체한다. */
@ExtendWith(MockitoExtension.class)
class BookServiceTest {

    private static final String ISBN = "9788932917245";

    @Mock
    BookSearchClient bookSearchClient;

    @Mock
    EditionRepository editionRepository;

    @Mock
    EditionWriter editionWriter;

    @InjectMocks
    BookService bookService;

    private final BookInfo littlePrince = book(ISBN, "어린 왕자", "앙투안 드 생텍쥐페리");
    private final Edition saved = Edition.create(Work.create("어린왕자::앙투안드생텍쥐페리", "어린 왕자", "앙투안 드 생텍쥐페리"),
            littlePrince);

    @Test
    void DB에_있으면_카카오를_부르지_않고_그대로_돌려준다() {
        given(editionRepository.findWithWorkByIsbn13(ISBN)).willReturn(Optional.of(saved));

        assertThat(bookService.getOrCreateEdition(ISBN)).isSameAs(saved);
        verifyNoInteractions(bookSearchClient, editionWriter);
    }

    @Test
    void DB에_없으면_카카오에서_다시_조회해_저장한다() {
        given(editionRepository.findWithWorkByIsbn13(ISBN)).willReturn(Optional.empty());
        given(bookSearchClient.findByIsbn13(ISBN)).willReturn(Optional.of(littlePrince));
        given(editionWriter.saveIfAbsent(littlePrince)).willReturn(saved);

        assertThat(bookService.getOrCreateEdition(ISBN)).isSameAs(saved);
    }

    @Test
    void 카카오에도_없으면_NOT_FOUND이고_저장하지_않는다() {
        given(editionRepository.findWithWorkByIsbn13(ISBN)).willReturn(Optional.empty());
        given(bookSearchClient.findByIsbn13(ISBN)).willReturn(Optional.empty());

        assertThatThrownBy(() -> bookService.getOrCreateEdition(ISBN))
                .extracting("errorCode").isEqualTo(ErrorCode.NOT_FOUND);
        verifyNoInteractions(editionWriter);
    }

    @Test
    void ISBN13이_없으면_ISBN13_REQUIRED() {
        assertThatThrownBy(() -> bookService.getOrCreateEdition(null))
                .extracting("errorCode").isEqualTo(ErrorCode.ISBN13_REQUIRED);
        assertThatThrownBy(() -> bookService.getOrCreateEdition(" "))
                .extracting("errorCode").isEqualTo(ErrorCode.ISBN13_REQUIRED);
    }

    @Test
    void ISBN13_형식이_틀리면_INVALID_INPUT이고_DB_카카오를_부르지_않는다() {
        assertThatThrownBy(() -> bookService.getOrCreateEdition("2090000162851"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);
        verify(editionRepository, never()).findWithWorkByIsbn13(anyString());
        verifyNoInteractions(bookSearchClient);
    }

    @Test
    void 동시_저장으로_유니크키에_걸리면_새_트랜잭션으로_한_번_더_해서_먼저_저장된_판본을_돌려준다() {
        given(editionRepository.findWithWorkByIsbn13(ISBN)).willReturn(Optional.empty());
        given(bookSearchClient.findByIsbn13(ISBN)).willReturn(Optional.of(littlePrince));
        given(editionWriter.saveIfAbsent(littlePrince))
                .willThrow(uniqueViolation("Duplicate entry '9788932917245' for key 'edition.uk_edition_isbn13'"))
                .willReturn(saved);

        assertThat(bookService.getOrCreateEdition(ISBN)).isSameAs(saved);
        verify(editionWriter, times(2)).saveIfAbsent(any());
    }

    @Test
    void 같은_작품을_동시에_처음_저장해_작품_유니크키에_걸려도_다시_시도한다() {
        given(editionRepository.findWithWorkByIsbn13(ISBN)).willReturn(Optional.empty());
        given(bookSearchClient.findByIsbn13(ISBN)).willReturn(Optional.of(littlePrince));
        given(editionWriter.saveIfAbsent(littlePrince))
                .willThrow(uniqueViolation("Duplicate entry 'x' for key 'work.uk_work_work_key'"))
                .willReturn(saved);

        assertThat(bookService.getOrCreateEdition(ISBN)).isSameAs(saved);
    }

    @Test
    void 작품_키와_판본_키에_차례로_걸려도_세_번째에_성공한다() {
        given(editionRepository.findWithWorkByIsbn13(ISBN)).willReturn(Optional.empty());
        given(bookSearchClient.findByIsbn13(ISBN)).willReturn(Optional.of(littlePrince));
        given(editionWriter.saveIfAbsent(littlePrince))
                .willThrow(uniqueViolation("for key 'work.uk_work_work_key'"))
                .willThrow(uniqueViolation("for key 'edition.uk_edition_isbn13'"))
                .willReturn(saved);

        assertThat(bookService.getOrCreateEdition(ISBN)).isSameAs(saved);
    }

    @Test
    void 충돌이_세_번_계속되면_더_하지_않고_던진다() {
        given(editionRepository.findWithWorkByIsbn13(ISBN)).willReturn(Optional.empty());
        given(bookSearchClient.findByIsbn13(ISBN)).willReturn(Optional.of(littlePrince));
        given(editionWriter.saveIfAbsent(littlePrince))
                .willThrow(uniqueViolation("for key 'edition.uk_edition_isbn13'"));

        assertThatThrownBy(() -> bookService.getOrCreateEdition(ISBN))
                .isInstanceOf(DataIntegrityViolationException.class);
        verify(editionWriter, times(3)).saveIfAbsent(any());
    }

    @Test
    void 유니크키가_아닌_DB_오류는_다시_시도하지_않고_그대로_던진다() {
        given(editionRepository.findWithWorkByIsbn13(ISBN)).willReturn(Optional.empty());
        given(bookSearchClient.findByIsbn13(ISBN)).willReturn(Optional.of(littlePrince));
        given(editionWriter.saveIfAbsent(littlePrince))
                .willThrow(uniqueViolation("Data too long for column 'title' at row 1"));

        assertThatThrownBy(() -> bookService.getOrCreateEdition(ISBN))
                .isInstanceOf(DataIntegrityViolationException.class);
        verify(editionWriter, times(1)).saveIfAbsent(any());
    }

    @Test
    void 카카오_호출이_실패하면_BOOK_API_ERROR가_그대로_나간다() {
        given(editionRepository.findWithWorkByIsbn13(ISBN)).willReturn(Optional.empty());
        given(bookSearchClient.findByIsbn13(ISBN)).willThrow(new BusinessException(ErrorCode.BOOK_API_ERROR));

        assertThatThrownBy(() -> bookService.getOrCreateEdition(ISBN))
                .extracting("errorCode").isEqualTo(ErrorCode.BOOK_API_ERROR);
    }

    private static DataIntegrityViolationException uniqueViolation(String message) {
        return new DataIntegrityViolationException("could not execute statement",
                new SQLIntegrityConstraintViolationException(message));
    }
}
