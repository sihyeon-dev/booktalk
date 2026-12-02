package com.booktalk.library.controller;

import static com.booktalk.book.BookFixtures.book;
import static com.booktalk.book.BookFixtures.testIsbn;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.booktalk.auth.jwt.JwtTokenProvider;
import com.booktalk.book.client.BookInfo;
import com.booktalk.book.client.BookSearchClient;
import com.booktalk.library.service.LibraryService;
import com.booktalk.member.entity.Member;
import com.booktalk.member.entity.Role;
import com.booktalk.member.repository.MemberRepository;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 독서 통계 API (api-spec.md 5.1 GET /api/shelves/me/stats, 5.2 GET /api/shelves/{shelfId}/stats).
 * 로컬 MySQL을 쓰고 카카오는 목이다. 지난 날짜의 완독 이력은 JDBC로 직접 넣는다(완독 API는 오늘 날짜만 쌓음).
 * 만든 회원·서재·판본은 끝날 때 직접 지운다. 테스트 ISBN은 300번대를 쓴다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ShelfStatsControllerTest {

    private static final int THIS_YEAR = LocalDate.now(ZoneId.of("Asia/Seoul")).getYear();

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtTokenProvider tokenProvider;

    @Autowired
    LibraryService libraryService;

    @Autowired
    MemberRepository memberRepository;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    TransactionTemplate transactionTemplate;

    @MockitoBean
    BookSearchClient bookSearchClient;

    private final Map<String, BookInfo> books = new HashMap<>();
    private final List<Long> memberIds = new ArrayList<>();
    private Long memberId;
    private String token;

    @BeforeEach
    void setUp() {
        given(bookSearchClient.findByIsbn13(anyString()))
                .willAnswer(inv -> Optional.ofNullable(books.get(inv.<String>getArgument(0))));
        memberId = newMember();
        token = bearer(memberId);
    }

    @AfterEach
    void cleanUp() {
        // 서재 책이 판본을 가리키므로 서재를 먼저 지운다(완독 이력은 CASCADE).
        for (Long id : memberIds) {
            jdbc.update("DELETE si FROM shelf_item si JOIN bookshelf s ON s.id = si.bookshelf_id WHERE s.member_id = ?", id);
            jdbc.update("DELETE sb FROM shelf_book sb JOIN bookshelf s ON s.id = sb.bookshelf_id WHERE s.member_id = ?", id);
            jdbc.update("DELETE FROM bookshelf WHERE member_id = ?", id);
            jdbc.update("DELETE FROM member WHERE id = ?", id);
        }
        for (String isbn : books.keySet()) {
            List<Long> workIds = jdbc.queryForList("SELECT work_id FROM edition WHERE isbn13 = ?", Long.class, isbn);
            jdbc.update("DELETE FROM edition WHERE isbn13 = ?", isbn);
            workIds.forEach(workId -> jdbc.update("DELETE FROM work WHERE id = ?", workId));
        }
    }

    @Test
    void 토큰_없이_내_통계를_부르면_401() throws Exception {
        mockMvc.perform(get("/api/shelves/me/stats"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_REQUIRED"));
    }

    @Test
    void 이력이_없으면_올해_12달이_모두_0이고_고를_연도는_올해뿐이다() throws Exception {
        mockMvc.perform(get("/api/shelves/me/stats").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.year").value(THIS_YEAR))
                .andExpect(jsonPath("$.years.length()").value(1))
                .andExpect(jsonPath("$.years[0]").value(THIS_YEAR))
                .andExpect(jsonPath("$.finishedCount").value(0))
                .andExpect(jsonPath("$.bookCount").value(0))
                .andExpect(jsonPath("$.rereadCount").value(0))
                .andExpect(jsonPath("$.months.length()").value(12))
                .andExpect(jsonPath("$.months[0].month").value(1))
                .andExpect(jsonPath("$.months[11].month").value(12))
                .andExpect(jsonPath("$.months[*].count").value(org.hamcrest.Matchers.everyItem(
                        org.hamcrest.Matchers.is(0))))
                .andExpect(jsonPath("$.topAuthors.length()").value(0));
    }

    @Test
    void 월별은_완독_이력마다_세고_재독도_따로_세며_연도_경계를_지킨다() throws Exception {
        int year = THIS_YEAR - 1;
        long first = add(register(301, "통계 첫 책", List.of("가 저자")));
        long second = add(register(302, "통계 둘째 책", List.of("나 저자", "다 저자")));
        long old = add(register(303, "통계 지난해 책", List.of("가 저자")));
        finish(first, 1, LocalDate.of(year, 1, 31));
        finish(first, 2, LocalDate.of(year, 2, 1));
        finish(second, 1, LocalDate.of(year, 2, 15));
        finish(second, 2, LocalDate.of(year, 12, 31));
        finish(old, 1, LocalDate.of(year - 1, 12, 31));
        finish(old, 2, LocalDate.of(THIS_YEAR, 1, 1));

        mockMvc.perform(get("/api/shelves/me/stats").param("year", String.valueOf(year))
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.year").value(year))
                .andExpect(jsonPath("$.years.length()").value(3))
                .andExpect(jsonPath("$.years[0]").value(THIS_YEAR))
                .andExpect(jsonPath("$.years[2]").value(year - 1))
                .andExpect(jsonPath("$.finishedCount").value(4))
                .andExpect(jsonPath("$.bookCount").value(2))
                .andExpect(jsonPath("$.rereadCount").value(2))
                .andExpect(jsonPath("$.months[0].count").value(1))
                .andExpect(jsonPath("$.months[1].count").value(2))
                .andExpect(jsonPath("$.months[2].count").value(0))
                .andExpect(jsonPath("$.months[11].count").value(1))
                .andExpect(jsonPath("$.topAuthors.length()").value(3))
                .andExpect(jsonPath("$.topAuthors[0].name").value("가 저자"))
                .andExpect(jsonPath("$.topAuthors[0].count").value(2))
                .andExpect(jsonPath("$.topAuthors[1].name").value("나 저자"))
                .andExpect(jsonPath("$.topAuthors[1].count").value(2))
                .andExpect(jsonPath("$.topAuthors[2].name").value("다 저자"));

        // year를 빼면 올해: 1월 1일 재독 한 건
        mockMvc.perform(get("/api/shelves/me/stats").header("Authorization", token))
                .andExpect(jsonPath("$.year").value(THIS_YEAR))
                .andExpect(jsonPath("$.finishedCount").value(1))
                .andExpect(jsonPath("$.rereadCount").value(1))
                .andExpect(jsonPath("$.months[0].count").value(1));
    }

    @Test
    void 연도가_범위를_벗어나거나_숫자가_아니면_400() throws Exception {
        for (String year : List.of("1999", String.valueOf(THIS_YEAR + 1), "abc")) {
            mockMvc.perform(get("/api/shelves/me/stats").param("year", year).header("Authorization", token))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        }
        mockMvc.perform(get("/api/shelves/me/stats").param("year", "2000").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.year").value(2000));
    }

    @Test
    void 다른_사람_서재_통계는_서재_정보와_같은_권한을_따른다() throws Exception {
        long book = add(register(304, "통계 공개 책", List.of("라 저자")));
        finish(book, 1, LocalDate.of(THIS_YEAR, 1, 1));
        long shelfId = shelfId(memberId);
        String other = bearer(newMember());

        mockMvc.perform(get("/api/shelves/" + shelfId + "/stats"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PRIVATE_SHELF"));
        mockMvc.perform(get("/api/shelves/" + shelfId + "/stats").header("Authorization", other))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/shelves/" + shelfId + "/stats").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.finishedCount").value(1));

        mockMvc.perform(patch("/api/shelves/me").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isPublic\":true}").header("Authorization", token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/shelves/" + shelfId + "/stats").param("year", String.valueOf(THIS_YEAR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.finishedCount").value(1))
                .andExpect(jsonPath("$.topAuthors[0].name").value("라 저자"));
        mockMvc.perform(get("/api/shelves/" + shelfId + "/stats").param("year", "1999"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/shelves/999999999/stats"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    // ---------- 도우미 ----------

    private Long newMember() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        Member member = transactionTemplate.execute(status -> {
            Member saved = memberRepository.save(
                    Member.join("stats-" + suffix + "@test.booktalk", "hash", "stats-" + suffix));
            libraryService.createShelf(saved);
            return saved;
        });
        memberIds.add(member.getId());
        return member.getId();
    }

    private String bearer(Long id) {
        return "Bearer " + tokenProvider.createAccessToken(id, Role.USER);
    }

    private long shelfId(Long id) {
        return jdbc.queryForObject("SELECT id FROM bookshelf WHERE member_id = ?", Long.class, id);
    }

    private String register(int number, String title, List<String> authors) {
        String isbn = testIsbn(number);
        BookInfo base = book(isbn, title, authors.getFirst());
        books.put(isbn, new BookInfo(base.isbn13(), base.title(), authors, base.translators(), base.publisher(),
                base.publishedDate(), base.thumbnailUrl(), base.description(), base.price(), base.salePrice()));
        return isbn;
    }

    private long add(String isbn) throws Exception {
        String response = mockMvc.perform(post("/api/shelves/me/books").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isbn13\":\"" + isbn + "\"}").header("Authorization", token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JsonPath.<Number>read(response, "$.shelfBookId").longValue();
    }

    /** 지난 날짜의 완독 이력 한 건을 넣고 회독 수를 맞춘다. */
    private void finish(long shelfBookId, int round, LocalDate date) {
        jdbc.update("INSERT INTO reading_history (shelf_book_id, round, finished_date, created_at) VALUES (?, ?, ?, NOW(6))",
                shelfBookId, round, date);
        jdbc.update("UPDATE shelf_book SET read_count = ?, read_status = 'DONE' WHERE id = ?", round, shelfBookId);
    }
}
