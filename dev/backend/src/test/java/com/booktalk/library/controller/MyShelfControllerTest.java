package com.booktalk.library.controller;

import static com.booktalk.book.BookFixtures.book;
import static com.booktalk.book.BookFixtures.testIsbn;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.booktalk.auth.jwt.JwtTokenProvider;
import com.booktalk.book.client.BookInfo;
import com.booktalk.book.client.BookSearchClient;
import com.booktalk.book.client.BookSearchPage;
import com.booktalk.book.repository.EditionRepository;
import com.booktalk.book.repository.WorkRepository;
import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;
import com.booktalk.library.entity.Bookshelf;
import com.booktalk.library.repository.BookshelfRepository;
import com.booktalk.library.repository.ReadingHistoryRepository;
import com.booktalk.library.repository.ShelfBookRepository;
import com.booktalk.library.repository.ShelfItemRepository;
import com.booktalk.library.service.LibraryService;
import com.booktalk.member.entity.Member;
import com.booktalk.member.entity.Role;
import com.booktalk.member.repository.MemberRepository;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 내 서재 API (api-spec.md 5.1)와 책 API의 서재 값(3장). 로컬 MySQL을 쓰고 카카오는 목이다.
 * 담기는 별도 트랜잭션으로 커밋하므로 테스트가 만든 행은 끝날 때 직접 지운다. 테스트 ISBN은 500번대를 쓴다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class MyShelfControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtTokenProvider tokenProvider;

    @Autowired
    LibraryService libraryService;

    @Autowired
    MemberRepository memberRepository;

    @Autowired
    BookshelfRepository bookshelfRepository;

    @Autowired
    ShelfBookRepository shelfBookRepository;

    @Autowired
    ReadingHistoryRepository readingHistoryRepository;

    @Autowired
    ShelfItemRepository shelfItemRepository;

    @Autowired
    EditionRepository editionRepository;

    @Autowired
    WorkRepository workRepository;

    @Autowired
    TransactionTemplate transactionTemplate;

    @MockitoBean
    BookSearchClient bookSearchClient;

    private final Map<String, BookInfo> books = new HashMap<>();
    private final List<Long> memberIds = new ArrayList<>();
    private String token;
    private Long memberId;
    private String nickname;

    @BeforeEach
    void setUp() {
        given(bookSearchClient.findByIsbn13(anyString()))
                .willAnswer(inv -> Optional.ofNullable(books.get(inv.<String>getArgument(0))));
        Member member = newMember();
        memberId = member.getId();
        nickname = member.getNickname();
        token = bearer(memberId);
    }

    @AfterEach
    void cleanUp() {
        transactionTemplate.executeWithoutResult(status -> {
            for (Long id : memberIds) {
                bookshelfRepository.findByMemberId(id).ifPresent(shelf -> {
                    // 완독으로 얻은 아이템(shelf_item)이 서재를 가리키므로 먼저 지운다.
                    shelfItemRepository.deleteAll(shelfItemRepository.findWithItemByShelfId(shelf.getId()));
                    shelfBookRepository.deleteAll(shelfBookRepository.findShelf(shelf.getId()));
                    shelfBookRepository.flush();
                    bookshelfRepository.delete(shelf);
                    bookshelfRepository.flush();
                });
                memberRepository.deleteById(id);
            }
        });
        List<Long> workIds = new ArrayList<>();
        for (String isbn : books.keySet()) {
            editionRepository.findWithWorkByIsbn13(isbn).ifPresent(edition -> {
                workIds.add(edition.getWork().getId());
                editionRepository.delete(edition);
            });
        }
        workIds.stream().distinct().forEach(workRepository::deleteById);
    }

    // ---------- 권한 ----------

    @Test
    void 토큰_없이_내_서재_API를_부르면_모두_401() throws Exception {
        List<MockHttpServletRequestBuilder> requests = List.of(
                get("/api/shelves/me"),
                get("/api/shelves/me/books"),
                json(post("/api/shelves/me/books"), "{\"isbn13\":\"9788932917245\"}"),
                json(patch("/api/shelves/me/books/1"), "{\"readStatus\":\"READING\"}"),
                post("/api/shelves/me/books/1/finish"),
                json(put("/api/shelves/me/books/order"), "{\"shelfBookIds\":[]}"),
                delete("/api/shelves/me/books/1"));
        for (MockHttpServletRequestBuilder request : requests) {
            mockMvc.perform(request)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("LOGIN_REQUIRED"));
        }
    }

    @Test
    void 토큰은_맞지만_회원이_없으면_401() throws Exception {
        String ghost = bearer(Long.MAX_VALUE - 11);
        mockMvc.perform(get("/api/shelves/me").header("Authorization", ghost))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_REQUIRED"));
        mockMvc.perform(get("/api/shelves/me/books").header("Authorization", ghost))
                .andExpect(status().isUnauthorized());
        String isbn = register(501, "서재 유령 회원");
        mockMvc.perform(json(post("/api/shelves/me/books"), body(isbn)).header("Authorization", ghost))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void 다른_회원의_책은_403_없는_책은_404() throws Exception {
        long mine = add(register(502, "서재 남의 책"), "BEFORE");
        String other = bearer(newMember().getId());

        for (MockHttpServletRequestBuilder request : List.of(
                json(patch("/api/shelves/me/books/" + mine), "{\"readStatus\":\"READING\"}"),
                post("/api/shelves/me/books/" + mine + "/finish"),
                delete("/api/shelves/me/books/" + mine))) {
            mockMvc.perform(request.header("Authorization", other))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }
        for (MockHttpServletRequestBuilder request : List.of(
                json(patch("/api/shelves/me/books/999999999"), "{\"readStatus\":\"READING\"}"),
                post("/api/shelves/me/books/999999999/finish"),
                delete("/api/shelves/me/books/999999999"))) {
            mockMvc.perform(request.header("Authorization", token))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        }
        assertThat(shelfBookRepository.findById(mine)).get()
                .satisfies(book -> assertThat(book.getReadCount()).isZero());
    }

    // ---------- 조회·담기 ----------

    @Test
    void 새_서재는_비공개이고_통계가_0이며_책상_단계다() throws Exception {
        mockMvc.perform(get("/api/shelves/me").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shelfId").isNumber())
                .andExpect(jsonPath("$.nickname").value(nickname))
                .andExpect(jsonPath("$.isPublic").value(false))
                .andExpect(jsonPath("$.theme").value((Object) null))
                .andExpect(jsonPath("$.stats.bookCount").value(0))
                .andExpect(jsonPath("$.stats.readCount").value(0))
                .andExpect(jsonPath("$.stats.finishedThisMonth").value(0))
                .andExpect(jsonPath("$.stats.likeCount").value(0))
                .andExpect(jsonPath("$.decor.stage").value("DESK"))
                .andExpect(jsonPath("$.decor.nextStage.stage").value("SMALL_SHELF"))
                .andExpect(jsonPath("$.decor.nextStage.readCountNeeded").value(6))
                .andExpect(jsonPath("$.decor.placedItems").isEmpty());
        mockMvc.perform(get("/api/shelves/me/books").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void 담으면_201이고_맨_끝에_꽂히며_담은_책_수가_오른다() throws Exception {
        String first = register(503, "서재 첫 책");
        String second = register(504, "서재 둘째 책");

        mockMvc.perform(json(post("/api/shelves/me/books"), body(first)).header("Authorization", token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.shelfBookId").isNumber())
                .andExpect(jsonPath("$.book.workId").isNumber())
                .andExpect(jsonPath("$.book.isbn13").value(first))
                .andExpect(jsonPath("$.book.title").value("서재 첫 책"))
                .andExpect(jsonPath("$.book.author").value("서재 저자"))
                .andExpect(jsonPath("$.readStatus").value("BEFORE"))
                .andExpect(jsonPath("$.readCount").value(0))
                .andExpect(jsonPath("$.lastFinishedDate").value((Object) null))
                .andExpect(jsonPath("$.oneLineReview").value((Object) null))
                .andExpect(jsonPath("$.spineColor").isString())
                .andExpect(jsonPath("$.coverSource").value("KAKAO"))
                .andExpect(jsonPath("$.coverUrl").value("https://example.com/cover.jpg"))
                .andExpect(jsonPath("$.sortOrder").value(1))
                .andExpect(jsonPath("$.unlocked").doesNotExist());
        LocalDateTime before = myShelf().getUpdatedAt();
        mockMvc.perform(json(post("/api/shelves/me/books"),
                        "{\"isbn13\":\"" + second + "\",\"coverSource\":\"NONE\",\"readStatus\":\"READING\"}")
                        .header("Authorization", token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.readStatus").value("READING"))
                .andExpect(jsonPath("$.coverSource").value("NONE"))
                .andExpect(jsonPath("$.coverUrl").value((Object) null))
                .andExpect(jsonPath("$.sortOrder").value(2));

        assertThat(myShelf().getBookCount()).isEqualTo(2);
        assertThat(myShelf().getUpdatedAt()).isAfter(before);
        mockMvc.perform(get("/api/shelves/me/books").header("Authorization", token))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].book.isbn13").value(first))
                .andExpect(jsonPath("$[1].book.isbn13").value(second))
                .andExpect(jsonPath("$[0].unlocked").doesNotExist());
    }

    @Test
    void 완독으로_담으면_완독_1회가_기록된다() throws Exception {
        String isbn = register(505, "서재 완독 담기");

        String response = mockMvc.perform(json(post("/api/shelves/me/books"),
                        "{\"isbn13\":\"" + isbn + "\",\"readStatus\":\"DONE\"}").header("Authorization", token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.readStatus").value("DONE"))
                .andExpect(jsonPath("$.readCount").value(1))
                .andExpect(jsonPath("$.lastFinishedDate").value(today()))
                .andExpect(jsonPath("$.unlocked.stage").value((Object) null))
                .andExpect(jsonPath("$.unlocked.items[0].code").value("POSTCARD_FRAME"))
                .andExpect(jsonPath("$.unlocked.items[0].name").value("엽서 액자"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(readingHistoryRepository.findByShelfBookIdOrderByRound(id(response))).hasSize(1);
        assertThat(myShelf().getMaxReadCount()).isEqualTo(1);
    }

    @Test
    void 표지가_없는_판본은_카카오_표지를_골라도_기본_표지가_된다() throws Exception {
        String isbn = testIsbn(506);
        books.put(isbn, new BookInfo(isbn, "서재 표지 없는 책", List.of(), List.of(), null, null, null, null,
                null, null));

        mockMvc.perform(json(post("/api/shelves/me/books"),
                        "{\"isbn13\":\"" + isbn + "\",\"coverSource\":\"KAKAO\"}").header("Authorization", token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.coverSource").value("NONE"))
                .andExpect(jsonPath("$.coverUrl").value((Object) null))
                .andExpect(jsonPath("$.book.author").value((Object) null));
    }

    @Test
    void 같은_판본을_다시_담으면_409_ALREADY_IN_LIBRARY() throws Exception {
        String isbn = register(507, "서재 중복");
        add(isbn, "BEFORE");

        mockMvc.perform(json(post("/api/shelves/me/books"), body(isbn)).header("Authorization", token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_IN_LIBRARY"));
        assertThat(myShelf().getBookCount()).isEqualTo(1);
    }

    @Test
    void 담기_입력_오류() throws Exception {
        for (String noIsbn : List.of("{}", "{\"isbn13\":null}", "{\"isbn13\":\"\"}")) {
            mockMvc.perform(json(post("/api/shelves/me/books"), noIsbn).header("Authorization", token))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("ISBN13_REQUIRED"));
        }
        mockMvc.perform(json(post("/api/shelves/me/books"), "{\"isbn13\":\"9788932917246\"}")
                        .header("Authorization", token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value("isbn13"));
        mockMvc.perform(json(post("/api/shelves/me/books"),
                        "{\"isbn13\":\"" + testIsbn(508) + "\",\"coverSource\":\"UPLOAD\"}")
                        .header("Authorization", token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("coverSource"));
        mockMvc.perform(json(post("/api/shelves/me/books"),
                        "{\"isbn13\":\"" + testIsbn(508) + "\",\"readStatus\":\"FINISHED\"}")
                        .header("Authorization", token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        // 카카오에도 없는 책
        mockMvc.perform(json(post("/api/shelves/me/books"), body(testIsbn(509))).header("Authorization", token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        given(bookSearchClient.findByIsbn13(testIsbn(510)))
                .willThrow(new BusinessException(ErrorCode.BOOK_API_ERROR));
        mockMvc.perform(json(post("/api/shelves/me/books"), body(testIsbn(510))).header("Authorization", token))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("BOOK_API_ERROR"));
        assertThat(myShelf().getBookCount()).isZero();
    }

    // ---------- 변경·완독 ----------

    @Test
    void 한줄평은_공백을_빼고_저장하고_빈_문자열이면_지운다() throws Exception {
        long id = add(register(511, "서재 한줄평"), "BEFORE");

        update(id, "{\"oneLineReview\":\"  다시 읽고 싶다  \"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.oneLineReview").value("다시 읽고 싶다"))
                .andExpect(jsonPath("$.readStatus").value("BEFORE"))
                .andExpect(jsonPath("$.unlocked").doesNotExist());
        update(id, "{\"readStatus\":\"READING\"}")
                .andExpect(jsonPath("$.oneLineReview").value("다시 읽고 싶다"));
        update(id, "{\"oneLineReview\":\"" + "가".repeat(100) + "\"}").andExpect(status().isOk());
        update(id, "{\"oneLineReview\":\"" + "가".repeat(101) + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("oneLineReview"));
        update(id, "{\"oneLineReview\":\"\"}")
                .andExpect(jsonPath("$.oneLineReview").value((Object) null));
        update(id, "{}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.readStatus").value("READING"));
        update(id, "{\"coverSource\":\"NONE\"}")
                .andExpect(jsonPath("$.coverSource").value("NONE"))
                .andExpect(jsonPath("$.coverUrl").value((Object) null));
        update(id, "{\"coverSource\":\"KAKAO\"}")
                .andExpect(jsonPath("$.coverUrl").value("https://example.com/cover.jpg"));
        update(id, "{\"coverSource\":\"UPLOAD\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("coverSource"));
    }

    @Test
    void DONE으로_바꾸면_완독_1회이고_다시_DONE은_그대로이며_상태를_되돌려도_기록은_남는다() throws Exception {
        long id = add(register(512, "서재 상태 변경"), "READING");

        update(id, "{\"readStatus\":\"DONE\"}")
                .andExpect(jsonPath("$.readStatus").value("DONE"))
                .andExpect(jsonPath("$.readCount").value(1))
                .andExpect(jsonPath("$.lastFinishedDate").value(today()))
                .andExpect(jsonPath("$.unlocked.items[0].code").value("POSTCARD_FRAME"));
        update(id, "{\"readStatus\":\"DONE\"}")
                .andExpect(jsonPath("$.readCount").value(1))
                .andExpect(jsonPath("$.unlocked").doesNotExist());
        update(id, "{\"readStatus\":\"READING\"}")
                .andExpect(jsonPath("$.readStatus").value("READING"))
                .andExpect(jsonPath("$.readCount").value(1))
                .andExpect(jsonPath("$.lastFinishedDate").value(today()));
        mockMvc.perform(get("/api/shelves/me").header("Authorization", token))
                .andExpect(jsonPath("$.stats.readCount").value(1));
        update(id, "{\"readStatus\":\"DONE\"}").andExpect(jsonPath("$.readCount").value(2));

        assertThat(readingHistoryRepository.findByShelfBookIdOrderByRound(id))
                .extracting("round").containsExactly(1, 2);
    }

    @Test
    void 완독_API는_부를_때마다_회독_수와_이력이_늘고_읽은_책_수는_책_수로_센다() throws Exception {
        long id = add(register(513, "서재 다시 완독"), "BEFORE");

        mockMvc.perform(post("/api/shelves/me/books/" + id + "/finish").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shelfBook.shelfBookId").value(id))
                .andExpect(jsonPath("$.shelfBook.readStatus").value("DONE"))
                .andExpect(jsonPath("$.shelfBook.readCount").value(1))
                .andExpect(jsonPath("$.shelfBook.lastFinishedDate").value(today()))
                .andExpect(jsonPath("$.shelfBook.unlocked").doesNotExist())
                .andExpect(jsonPath("$.unlocked.stage").value((Object) null))
                .andExpect(jsonPath("$.unlocked.items.length()").value(1));
        // 같은 책을 다시 완독해도 읽은 권수는 1이라 새 아이템이 없다
        mockMvc.perform(post("/api/shelves/me/books/" + id + "/finish").header("Authorization", token))
                .andExpect(jsonPath("$.shelfBook.readCount").value(2))
                .andExpect(jsonPath("$.unlocked.items").isEmpty());

        mockMvc.perform(get("/api/shelves/me").header("Authorization", token))
                .andExpect(jsonPath("$.stats.bookCount").value(1))
                .andExpect(jsonPath("$.stats.readCount").value(1))
                .andExpect(jsonPath("$.stats.finishedThisMonth").value(2));
    }

    @Test
    void 읽은_권수가_6이_되면_단계가_오르고_책을_빼도_내려가지_않는다() throws Exception {
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            ids.add(add(register(520 + i, "서재 단계 " + i), "DONE"));
        }
        String sixth = register(525, "서재 단계 여섯째");

        mockMvc.perform(json(post("/api/shelves/me/books"),
                        "{\"isbn13\":\"" + sixth + "\",\"readStatus\":\"DONE\"}").header("Authorization", token))
                .andExpect(jsonPath("$.unlocked.stage").value("SMALL_SHELF"));
        mockMvc.perform(delete("/api/shelves/me/books/" + ids.get(0)).header("Authorization", token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/shelves/me").header("Authorization", token))
                .andExpect(jsonPath("$.stats.readCount").value(5))
                .andExpect(jsonPath("$.decor.stage").value("SMALL_SHELF"))
                .andExpect(jsonPath("$.decor.nextStage.stage").value("LIBRARY"))
                .andExpect(jsonPath("$.decor.nextStage.readCountNeeded").value(21));
        // 다시 6권이 되어도 이미 오른 단계라 알리지 않는다
        long again = add(register(526, "서재 단계 일곱째"), "BEFORE");
        mockMvc.perform(post("/api/shelves/me/books/" + again + "/finish").header("Authorization", token))
                .andExpect(jsonPath("$.unlocked.stage").value((Object) null));
    }

    // ---------- 순서·빼기 ----------

    @Test
    void 순서를_저장하면_1부터_다시_번호를_매기고_새_책은_맨_끝에_꽂힌다() throws Exception {
        long a = add(register(530, "서재 순서 가"), "BEFORE");
        long b = add(register(531, "서재 순서 나"), "BEFORE");
        long c = add(register(532, "서재 순서 다"), "BEFORE");

        saveOrder("[" + c + "," + a + "," + b + "]").andExpect(status().isNoContent());

        mockMvc.perform(get("/api/shelves/me/books").header("Authorization", token))
                .andExpect(jsonPath("$[0].shelfBookId").value(c))
                .andExpect(jsonPath("$[1].shelfBookId").value(a))
                .andExpect(jsonPath("$[2].shelfBookId").value(b))
                .andExpect(jsonPath("$[0].sortOrder").value(1))
                .andExpect(jsonPath("$[2].sortOrder").value(3));
        mockMvc.perform(delete("/api/shelves/me/books/" + a).header("Authorization", token))
                .andExpect(status().isNoContent());
        long d = add(register(533, "서재 순서 라"), "BEFORE");
        mockMvc.perform(get("/api/shelves/me/books").header("Authorization", token))
                .andExpect(jsonPath("$[2].shelfBookId").value(d))
                .andExpect(jsonPath("$[2].sortOrder").value(4));
    }

    @Test
    void 순서에_빠지거나_겹치거나_남의_책이_있으면_400이고_바꾸지_않는다() throws Exception {
        long a = add(register(534, "서재 순서 오류 가"), "BEFORE");
        long b = add(register(535, "서재 순서 오류 나"), "BEFORE");

        for (String ids : List.of("[" + b + "]", "[" + b + "," + b + "]", "[" + b + "," + a + "," + a + "]",
                "[" + b + "," + a + ",999999999]", "[" + b + ",999999999]", "[]")) {
            saveOrder(ids)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        }
        saveOrder("[" + b + ",null]").andExpect(status().isBadRequest());
        mockMvc.perform(json(put("/api/shelves/me/books/order"), "{}").header("Authorization", token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("shelfBookIds"));

        mockMvc.perform(get("/api/shelves/me/books").header("Authorization", token))
                .andExpect(jsonPath("$[0].shelfBookId").value(a))
                .andExpect(jsonPath("$[1].shelfBookId").value(b));
    }

    @Test
    void 빼면_204이고_완독_이력도_지워지며_담은_책_수가_준다() throws Exception {
        String isbn = register(536, "서재 빼기");
        long id = add(isbn, "DONE");

        mockMvc.perform(delete("/api/shelves/me/books/" + id).header("Authorization", token))
                .andExpect(status().isNoContent());

        assertThat(shelfBookRepository.findById(id)).isEmpty();
        assertThat(readingHistoryRepository.findByShelfBookIdOrderByRound(id)).isEmpty();
        assertThat(myShelf().getBookCount()).isZero();
        // 책 정보(판본)는 남고, 다시 담을 수 있다
        assertThat(editionRepository.findWithWorkByIsbn13(isbn)).isPresent();
        add(isbn, "BEFORE");
    }

    // ---------- 책 API의 서재 값 (api-spec.md 3장) ----------

    @Test
    void 책_상세와_검색에_내_서재_여부와_읽은_회원_수가_채워진다() throws Exception {
        // 같은 작품의 판본 둘
        String first = register(540, "서재 읽은 회원(초판)");
        String second = register(541, "서재 읽은 회원(개정판)");
        long mine = add(first, "BEFORE");
        String otherToken = bearer(newMember().getId());

        mockMvc.perform(get("/api/books/" + first).header("Authorization", token))
                .andExpect(jsonPath("$.inMyShelf").value(true))
                .andExpect(jsonPath("$.readerCount").value(0));

        // 나는 두 판본을 모두 완독(한 사람으로 셈), 다른 회원은 개정판 완독
        mockMvc.perform(post("/api/shelves/me/books/" + mine + "/finish").header("Authorization", token));
        add(second, "DONE");
        mockMvc.perform(json(post("/api/shelves/me/books"),
                        "{\"isbn13\":\"" + second + "\",\"readStatus\":\"DONE\"}").header("Authorization", otherToken))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/books/" + first).header("Authorization", otherToken))
                .andExpect(jsonPath("$.inMyShelf").value(false))
                .andExpect(jsonPath("$.readerCount").value(2));
        mockMvc.perform(get("/api/books/" + first))
                .andExpect(jsonPath("$.inMyShelf").value(false))
                .andExpect(jsonPath("$.readerCount").value(2));

        BookInfo noIsbn = new BookInfo(null, "서재 ISBN 없음", List.of(), List.of(), null, null, null, null, null, null);
        given(bookSearchClient.search(any())).willReturn(new BookSearchPage(
                List.of(books.get(first), noIsbn, book(testIsbn(542), "서재 안 담은 책", "서재 저자")), true));
        mockMvc.perform(get("/api/books/search").param("query", "서재").header("Authorization", token))
                .andExpect(jsonPath("$.items[0].inMyShelf").value(true))
                .andExpect(jsonPath("$.items[1].inMyShelf").value(false))
                .andExpect(jsonPath("$.items[2].inMyShelf").value(false));
        mockMvc.perform(get("/api/books/search").param("query", "서재").with(request -> {
                    request.setRemoteAddr("10.55.0.1");
                    return request;
                }))
                .andExpect(jsonPath("$.items[0].inMyShelf").value(false));
    }

    // ---------- 동시 요청 ----------

    @Test
    void 동시에_담아도_순서와_책_수가_어긋나지_않고_같은_책은_한_번만_담긴다() throws Exception {
        List<String> isbns = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            isbns.add(register(550 + i, "서재 동시 담기 " + i));
        }
        // 서로 다른 책 6권 + 첫 책을 3번 더
        List<String> targets = new ArrayList<>(isbns);
        targets.addAll(List.of(isbns.get(0), isbns.get(0), isbns.get(0)));

        List<Throwable> failures = runTogether(targets.stream()
                .<Callable<Object>>map(isbn -> () -> libraryService.addBook(memberId,
                        new com.booktalk.library.dto.ShelfBookAddRequest(isbn, null, null)))
                .toList());

        assertThat(failures).hasSize(3).allSatisfy(failure -> assertThat(failure)
                .extracting("errorCode").isEqualTo(ErrorCode.ALREADY_IN_LIBRARY));
        assertThat(myShelf().getBookCount()).isEqualTo(6);
        assertThat(libraryService.getMyBooks(memberId))
                .extracting("sortOrder").containsExactly(1, 2, 3, 4, 5, 6);
    }

    @Test
    void 동시에_완독해도_회독_수와_이력이_하나씩_쌓인다() throws Exception {
        long id = add(register(560, "서재 동시 완독"), "BEFORE");

        List<Throwable> failures = runTogether(java.util.Collections.nCopies(5,
                (Callable<Object>) () -> libraryService.finishBook(memberId, id)));

        assertThat(failures).isEmpty();
        assertThat(shelfBookRepository.findById(id)).get()
                .satisfies(book -> assertThat(book.getReadCount()).isEqualTo(5));
        assertThat(readingHistoryRepository.findByShelfBookIdOrderByRound(id))
                .extracting("round").containsExactly(1, 2, 3, 4, 5);
    }

    // ---------- 도움 메서드 ----------

    private static List<Throwable> runTogether(List<Callable<Object>> tasks) throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Object>> results = new ArrayList<>();
        List<Throwable> failures = new ArrayList<>();
        try {
            for (Callable<Object> task : tasks) {
                results.add(pool.submit(() -> {
                    start.await();
                    return task.call();
                }));
            }
            start.countDown();
            for (Future<Object> result : results) {
                try {
                    result.get();
                } catch (ExecutionException e) {
                    failures.add(e.getCause());
                }
            }
        } finally {
            pool.shutdown();
        }
        return failures;
    }

    private Member newMember() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        Member member = transactionTemplate.execute(status -> {
            Member saved = memberRepository.save(
                    Member.join("shelf-" + suffix + "@test.booktalk", "hash", "shelf-" + suffix));
            libraryService.createShelf(saved);
            return saved;
        });
        memberIds.add(member.getId());
        return member;
    }

    private String bearer(Long id) {
        return "Bearer " + tokenProvider.createAccessToken(id, Role.USER);
    }

    private Bookshelf myShelf() {
        return bookshelfRepository.findByMemberId(memberId).orElseThrow();
    }

    private String register(int number, String title) {
        String isbn = testIsbn(number);
        books.put(isbn, book(isbn, title, "서재 저자"));
        return isbn;
    }

    private long add(String isbn, String readStatus) throws Exception {
        String response = mockMvc.perform(json(post("/api/shelves/me/books"),
                        "{\"isbn13\":\"" + isbn + "\",\"readStatus\":\"" + readStatus + "\"}")
                        .header("Authorization", token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return id(response);
    }

    private static long id(String response) {
        return JsonPath.<Number>read(response, "$.shelfBookId").longValue();
    }

    private org.springframework.test.web.servlet.ResultActions update(long id, String body) throws Exception {
        return mockMvc.perform(json(patch("/api/shelves/me/books/" + id), body).header("Authorization", token));
    }

    private org.springframework.test.web.servlet.ResultActions saveOrder(String ids) throws Exception {
        return mockMvc.perform(json(put("/api/shelves/me/books/order"), "{\"shelfBookIds\":" + ids + "}")
                .header("Authorization", token));
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static String body(String isbn) {
        return "{\"isbn13\":\"" + isbn + "\"}";
    }

    private static String today() {
        return LocalDate.now(ZoneId.of("Asia/Seoul")).toString();
    }
}
