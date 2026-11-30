package com.booktalk.book.controller;

import static com.booktalk.book.BookFixtures.book;
import static com.booktalk.book.BookFixtures.testIsbn;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.booktalk.auth.jwt.JwtTokenProvider;
import com.booktalk.book.client.BookInfo;
import com.booktalk.book.client.BookSearchClient;
import com.booktalk.book.client.BookSearchCondition;
import com.booktalk.book.client.BookSearchPage;
import com.booktalk.book.entity.Edition;
import com.booktalk.book.repository.EditionRepository;
import com.booktalk.book.repository.WorkRepository;
import com.booktalk.book.service.BookService;
import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;
import com.booktalk.member.entity.Role;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * 책 API (api-spec.md 3장). 카카오는 목으로 대체한다. 호출 제한 카운터가 테스트 사이에 섞이지 않도록
 * 검색 요청마다 다른 IP를 쓴다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class BookControllerTest {

    private static final AtomicInteger IP_SEQ = new AtomicInteger();

    @Autowired
    MockMvc mockMvc;

    @Autowired
    BookService bookService;

    @Autowired
    EditionRepository editionRepository;

    @Autowired
    WorkRepository workRepository;

    @Autowired
    JwtTokenProvider tokenProvider;

    @MockitoBean
    BookSearchClient bookSearchClient;

    private final List<String> savedIsbns = new java.util.ArrayList<>();

    @AfterEach
    void cleanUp() {
        // EditionWriter는 별도 트랜잭션으로 커밋하므로 테스트가 만든 행을 직접 지운다.
        for (String isbn : savedIsbns) {
            editionRepository.findWithWorkByIsbn13(isbn).ifPresent(edition -> {
                editionRepository.delete(edition);
                workRepository.deleteById(edition.getWork().getId());
            });
        }
    }

    private static RequestPostProcessor newIp() {
        int n = IP_SEQ.incrementAndGet();
        return request -> {
            request.setRemoteAddr("10.77." + (n / 250) + "." + (n % 250 + 1));
            return request;
        };
    }

    // ---------- 검색 ----------

    @Test
    void 검색은_0부터_받은_page를_1부터로_바꿔_부르고_Slice_모양으로_돌려준다() throws Exception {
        BookInfo selectable = book("9788932917245", "어린 왕자", "앙투안 드 생텍쥐페리");
        BookInfo noIsbn = new BookInfo(null, "어린 왕자(체험판)", List.of(), List.of(), null, null, null, null, null, null);
        given(bookSearchClient.search(any())).willReturn(new BookSearchPage(List.of(selectable, noIsbn), false));

        mockMvc.perform(get("/api/books/search").param("query", "  어린 왕자 ").param("page", "2").param("size", "2")
                        .with(newIp()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(2))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.hasNext").value(true))
                .andExpect(jsonPath("$.items[0].isbn13").value("9788932917245"))
                .andExpect(jsonPath("$.items[0].authors[0]").value("앙투안 드 생텍쥐페리"))
                .andExpect(jsonPath("$.items[0].publishedDate").value("2020-01-02"))
                .andExpect(jsonPath("$.items[0].selectable").value(true))
                .andExpect(jsonPath("$.items[0].inMyShelf").value(false))
                .andExpect(jsonPath("$.items[1].isbn13").doesNotExist())
                .andExpect(jsonPath("$.items[1].selectable").value(false));

        verify(bookSearchClient).search(new BookSearchCondition("어린 왕자", null, "accuracy", 3, 2));
    }

    @Test
    void 마지막_페이지면_hasNext는_false() throws Exception {
        given(bookSearchClient.search(any())).willReturn(new BookSearchPage(List.of(), true));

        mockMvc.perform(get("/api/books/search").param("query", "없는책제목").with(newIp()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.hasNext").value(false));
    }

    @Test
    void 검색어가_비면_400_INVALID_INPUT이고_카카오를_부르지_않는다() throws Exception {
        mockMvc.perform(get("/api/books/search").param("query", "   ").with(newIp()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value("query"));
        mockMvc.perform(get("/api/books/search").with(newIp()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("query"));

        verifyNoInteractions(bookSearchClient);
    }

    @Test
    void 검색_대상_정렬_size_page가_허용_범위를_벗어나면_400() throws Exception {
        mockMvc.perform(get("/api/books/search").param("query", "a").param("target", "author").with(newIp()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("target"));
        mockMvc.perform(get("/api/books/search").param("query", "a").param("sort", "popular").with(newIp()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("sort"));
        mockMvc.perform(get("/api/books/search").param("query", "a").param("size", "51").with(newIp()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("size"));
        mockMvc.perform(get("/api/books/search").param("query", "a").param("page", "50").with(newIp()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("page"));
        mockMvc.perform(get("/api/books/search").param("query", "a").param("page", "x").with(newIp()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    void 카카오_호출이_실패하면_502_BOOK_API_ERROR() throws Exception {
        given(bookSearchClient.search(any())).willThrow(new BusinessException(ErrorCode.BOOK_API_ERROR));

        mockMvc.perform(get("/api/books/search").param("query", "데미안").with(newIp()))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("BOOK_API_ERROR"));
    }

    @Test
    void 같은_IP가_1분에_30번을_넘게_검색하면_429_TOO_MANY_REQUESTS() throws Exception {
        given(bookSearchClient.search(any())).willReturn(new BookSearchPage(List.of(), true));
        RequestPostProcessor ip = newIp();
        for (int i = 0; i < 30; i++) {
            mockMvc.perform(get("/api/books/search").param("query", "데미안").with(ip))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(get("/api/books/search").param("query", "데미안").with(ip))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "60"))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"))
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.timestamp").exists());
        // 다른 IP는 영향 없음
        mockMvc.perform(get("/api/books/search").param("query", "데미안").with(newIp()))
                .andExpect(status().isOk());
    }

    @Test
    void 회원은_IP가_아니라_계정으로_센다() throws Exception {
        given(bookSearchClient.search(any())).willReturn(new BookSearchPage(List.of(), true));
        String token = tokenProvider.createAccessToken(Long.MAX_VALUE - 7, Role.USER);
        // 회원 한도(60)는 비회원 한도(30)보다 크다. IP를 바꿔 가며 보내도 계정 하나로 센다.
        for (int i = 0; i < 60; i++) {
            mockMvc.perform(get("/api/books/search").param("query", "데미안").with(newIp())
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(get("/api/books/search").param("query", "데미안").with(newIp())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void 호출_제한은_검색에만_걸리고_상세에는_걸리지_않는다() throws Exception {
        String isbn = testIsbn(1);
        given(bookSearchClient.findByIsbn13(isbn)).willReturn(Optional.of(book(isbn, "상세", "저자")));
        RequestPostProcessor ip = newIp();
        for (int i = 0; i < 35; i++) {
            mockMvc.perform(get("/api/books/" + isbn).with(ip)).andExpect(status().isOk());
        }
    }

    // ---------- 상세 ----------

    @Test
    void 저장되지_않은_책의_상세는_카카오_값이고_workId는_null이며_저장하지_않는다() throws Exception {
        String isbn = testIsbn(2);
        given(bookSearchClient.findByIsbn13(isbn)).willReturn(Optional.of(book(isbn, "테스트 책", "테스트 저자")));

        mockMvc.perform(get("/api/books/" + isbn))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isbn13").value(isbn))
                .andExpect(jsonPath("$.title").value("테스트 책"))
                .andExpect(jsonPath("$.price").value(10000))
                .andExpect(jsonPath("$.salePrice").value(9000))
                .andExpect(jsonPath("$.workId").value((Object) null))
                .andExpect(jsonPath("$.readerCount").value(0))
                .andExpect(jsonPath("$.inMyShelf").value(false));

        assertThat(editionRepository.findWithWorkByIsbn13(isbn)).isEmpty();
    }

    @Test
    void 저장된_책의_상세는_DB_값이고_workId가_있으며_카카오를_부르지_않는다() throws Exception {
        String isbn = testIsbn(3);
        savedIsbns.add(isbn);
        given(bookSearchClient.findByIsbn13(isbn)).willReturn(Optional.of(book(isbn, "저장된 책(개정판)", "저장 저자")));
        Edition edition = bookService.getOrCreateEdition(isbn);
        org.mockito.Mockito.clearInvocations(bookSearchClient);

        mockMvc.perform(get("/api/books/" + isbn))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("저장된 책(개정판)"))
                .andExpect(jsonPath("$.authors[0]").value("저장 저자"))
                .andExpect(jsonPath("$.translators[0]").value("번역가"))
                .andExpect(jsonPath("$.workId").value(edition.getWork().getId()));

        verifyNoInteractions(bookSearchClient);
    }

    @Test
    void ISBN13_형식이_틀리면_400_INVALID_INPUT() throws Exception {
        for (String bad : List.of("123", "9788932917246", "2090000162851", "97889329172X5")) {
            mockMvc.perform(get("/api/books/" + bad))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                    .andExpect(jsonPath("$.errors[0].field").value("isbn13"));
        }
        verifyNoInteractions(bookSearchClient);
    }

    @Test
    void DB에도_카카오에도_없는_책은_404_NOT_FOUND() throws Exception {
        String isbn = testIsbn(4);
        given(bookSearchClient.findByIsbn13(isbn)).willReturn(Optional.empty());

        mockMvc.perform(get("/api/books/" + isbn))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }
}
