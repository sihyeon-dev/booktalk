package com.booktalk.library.controller;

import static com.booktalk.book.BookFixtures.book;
import static com.booktalk.book.BookFixtures.testIsbn;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.booktalk.auth.jwt.JwtTokenProvider;
import com.booktalk.book.client.BookInfo;
import com.booktalk.book.client.BookSearchClient;
import com.booktalk.book.repository.EditionRepository;
import com.booktalk.book.repository.WorkRepository;
import com.booktalk.library.repository.BookshelfRepository;
import com.booktalk.library.repository.ShelfBookRepository;
import com.booktalk.library.repository.ShelfItemRepository;
import com.booktalk.library.service.LibraryService;
import com.booktalk.member.entity.Member;
import com.booktalk.member.entity.Role;
import com.booktalk.member.repository.MemberRepository;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 서재 꾸미기 (api-spec.md 5.1 decor·아이템, prd.md 4.4, shelf-3d.md 6.2): 성장 단계, 완독 때 아이템 해금, 자유 배치(면·좌표·회전) 놓기·옮기기·빼기,
 * 다른 사람 서재의 놓인 아이템. 로컬 MySQL과 시드 아이템(V2)을 쓴다. 테스트 ISBN은 800번대를 쓴다.
 * 높은 단계는 책을 수십 권 담는 대신 bookshelf.max_read_count를 직접 올려 만든다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ShelfDecorControllerTest {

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
    ShelfItemRepository shelfItemRepository;

    @Autowired
    EditionRepository editionRepository;

    @Autowired
    WorkRepository workRepository;

    @Autowired
    TransactionTemplate transactionTemplate;

    @Autowired
    JdbcTemplate jdbc;

    @MockitoBean
    BookSearchClient bookSearchClient;

    private final Map<String, BookInfo> books = new HashMap<>();
    private final List<Long> memberIds = new ArrayList<>();
    private String token;
    private Long memberId;

    @BeforeEach
    void setUp() {
        given(bookSearchClient.findByIsbn13(anyString()))
                .willAnswer(inv -> Optional.ofNullable(books.get(inv.<String>getArgument(0))));
        memberId = newMember().getId();
        token = bearer(memberId);
    }

    @AfterEach
    void cleanUp() {
        transactionTemplate.executeWithoutResult(status -> {
            for (Long id : memberIds) {
                bookshelfRepository.findByMemberId(id).ifPresent(shelf -> {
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

    @Test
    void 토큰_없이_아이템_API를_부르면_401() throws Exception {
        for (MockHttpServletRequestBuilder request : List.of(
                get("/api/shelves/me/items"),
                json(put("/api/shelves/me/items/1/placement"), "{\"surface\":\"FLOOR\",\"x\":0,\"y\":0,\"z\":0}"))) {
            mockMvc.perform(request)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("LOGIN_REQUIRED"));
        }
    }

    @Test
    void 새_서재는_책상_단계이고_아이템_5개가_모두_잠겨_있다() throws Exception {
        mockMvc.perform(get("/api/shelves/me").header("Authorization", token))
                .andExpect(jsonPath("$.decor.stage").value("DESK"))
                .andExpect(jsonPath("$.decor.maxReadCount").value(0))
                .andExpect(jsonPath("$.decor.placedItems").isEmpty());
        mockMvc.perform(get("/api/shelves/me/items").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[*].code").value(org.hamcrest.Matchers.contains(
                        "POSTCARD_FRAME", "FLOOR_LAMP", "VASE", "SIDE_TABLE", "ARMCHAIR")))
                .andExpect(jsonPath("$[0].name").value("엽서 액자"))
                .andExpect(jsonPath("$[0].slotType").value("WALL"))
                .andExpect(jsonPath("$[0].minStage").value("DESK"))
                .andExpect(jsonPath("$[0].unlockType").value("READ_COUNT"))
                .andExpect(jsonPath("$[0].unlockValue").value(1))
                .andExpect(jsonPath("$[0].unlocked").value(false))
                .andExpect(jsonPath("$[0].placement").value((Object) null))
                .andExpect(jsonPath("$[*].unlockValue").value(org.hamcrest.Matchers.contains(1, 3, 5, 10, 16)))
                .andExpect(jsonPath("$[?(@.unlocked == true)]").isEmpty());
    }

    @Test
    void 첫_완독으로_엽서_액자를_얻고_놓고_옮기고_보관함으로_뺀다() throws Exception {
        long book = add(register(801, "꾸미기 첫 완독"), "BEFORE");
        mockMvc.perform(post("/api/shelves/me/books/" + book + "/finish").header("Authorization", token))
                .andExpect(jsonPath("$.unlocked.items.length()").value(1))
                .andExpect(jsonPath("$.unlocked.items[0].code").value("POSTCARD_FRAME"));
        long frame = itemId("POSTCARD_FRAME");
        mockMvc.perform(get("/api/shelves/me/items").header("Authorization", token))
                .andExpect(jsonPath("$[0].unlocked").value(true))
                .andExpect(jsonPath("$[0].placement").value((Object) null))
                .andExpect(jsonPath("$[1].unlocked").value(false));

        place(frame, wall(-0.5, 2.0, -2.48))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itemId").value(frame))
                .andExpect(jsonPath("$.unlocked").value(true))
                .andExpect(jsonPath("$.placement.surface").value("WALL"))
                .andExpect(jsonPath("$.placement.x").value(-0.5))
                .andExpect(jsonPath("$.placement.y").value(2.0))
                .andExpect(jsonPath("$.placement.z").value(-2.48));
        mockMvc.perform(get("/api/shelves/me").header("Authorization", token))
                .andExpect(jsonPath("$.decor.placedItems.length()").value(1))
                .andExpect(jsonPath("$.decor.placedItems[0].itemId").value(frame))
                .andExpect(jsonPath("$.decor.placedItems[0].code").value("POSTCARD_FRAME"))
                .andExpect(jsonPath("$.decor.placedItems[0].name").value("엽서 액자"))
                .andExpect(jsonPath("$.decor.placedItems[0].slotType").value("WALL"))
                .andExpect(jsonPath("$.decor.placedItems[0].placement.surface").value("WALL"))
                .andExpect(jsonPath("$.decor.placedItems[0].placement.x").value(-0.5));

        // 좌표는 소수 둘째 자리까지 저장한다
        place(frame, wall(0.333, 2.0, -2.48)).andExpect(jsonPath("$.placement.x").value(0.33));
        place(frame, wall(0.333, 2.0, -2.48)).andExpect(status().isOk());
        mockMvc.perform(get("/api/shelves/me/items").header("Authorization", token))
                .andExpect(jsonPath("$[0].placement.x").value(0.33));

        place(frame, "{\"surface\":null}").andExpect(status().isOk()).andExpect(jsonPath("$.placement").value((Object) null));
        mockMvc.perform(get("/api/shelves/me").header("Authorization", token))
                .andExpect(jsonPath("$.decor.placedItems").isEmpty());
        assertThat(shelfItemRepository.findWithItemByShelfId(shelfId())).hasSize(1);
    }

    @Test
    void 꾸미기_전에_조건을_채운_아이템은_다음_완독_때_한꺼번에_열린다() throws Exception {
        setMaxReadCount(5);
        long first = add(register(802, "꾸미기 몰아 받기"), "BEFORE");
        mockMvc.perform(post("/api/shelves/me/books/" + first + "/finish").header("Authorization", token))
                .andExpect(jsonPath("$.unlocked.stage").value((Object) null))
                .andExpect(jsonPath("$.unlocked.items[*].code")
                        .value(org.hamcrest.Matchers.contains("POSTCARD_FRAME", "FLOOR_LAMP", "VASE")));
        // PATCH로 DONE이 되어도 같은 판정을 거친다: 읽은 권수 2는 최고 기록 5보다 작아 새 아이템이 없다
        long second = add(register(803, "꾸미기 둘째"), "READING");
        mockMvc.perform(json(patch("/api/shelves/me/books/" + second), "{\"readStatus\":\"DONE\"}")
                        .header("Authorization", token))
                .andExpect(jsonPath("$.unlocked.items").isEmpty());
    }

    @Test
    void 여섯째_완독은_작은_책장으로_커진다() throws Exception {
        setMaxReadCount(5);
        jdbc.update("""
                INSERT INTO shelf_item (bookshelf_id, item_id, acquired_at)
                SELECT ?, id, NOW(6) FROM item WHERE unlock_value <= 5
                """, shelfId());
        for (int i = 0; i < 5; i++) {
            add(register(810 + i, "꾸미기 단계 " + i), "DONE");
        }
        mockMvc.perform(json(post("/api/shelves/me/books"),
                        "{\"isbn13\":\"" + register(815, "꾸미기 여섯째") + "\",\"readStatus\":\"DONE\"}")
                        .header("Authorization", token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.unlocked.stage").value("SMALL_SHELF"))
                .andExpect(jsonPath("$.unlocked.items").isEmpty());
        mockMvc.perform(get("/api/shelves/me").header("Authorization", token))
                .andExpect(jsonPath("$.decor.stage").value("SMALL_SHELF"));
    }

    @Test
    void 작은_책장_단계에서는_10권까지의_아이템이_열린다() throws Exception {
        setMaxReadCount(12);
        mockMvc.perform(get("/api/shelves/me").header("Authorization", token))
                .andExpect(jsonPath("$.decor.stage").value("SMALL_SHELF"))
                .andExpect(jsonPath("$.decor.maxReadCount").value(12));
        mockMvc.perform(get("/api/shelves/me/items").header("Authorization", token))
                .andExpect(jsonPath("$[?(@.unlocked == true)].code").value(org.hamcrest.Matchers.contains(
                        "POSTCARD_FRAME", "FLOOR_LAMP", "VASE", "SIDE_TABLE")));
        // 얻은 기록이 없던 열린 아이템도 바로 놓을 수 있다. 한 면에 여러 물건을 놓을 수 있다(겹치는지는 프론트가 막는다)
        place(itemId("FLOOR_LAMP"), floor(-2.5, 0, -1.8, 0)).andExpect(status().isOk());
        place(itemId("VASE"), floor(0.5, 0, 0, 90)).andExpect(status().isOk());
        place(itemId("SIDE_TABLE"), floor(2.5, 0, -1.5, 45)).andExpect(status().isOk());
        mockMvc.perform(get("/api/shelves/me").header("Authorization", token))
                .andExpect(jsonPath("$.decor.placedItems[*].code")
                        .value(org.hamcrest.Matchers.contains("FLOOR_LAMP", "VASE", "SIDE_TABLE")));
    }

    @Test
    void 놓기_오류() throws Exception {
        setMaxReadCount(12);
        long lamp = itemId("FLOOR_LAMP");

        place(itemId("ARMCHAIR"), floor(0, 0, 0, 0))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("ITEM_LOCKED"));
        place(itemId("ARMCHAIR"), "{\"surface\":null}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("ITEM_LOCKED"));
        place(lamp, wall(0, 2, -2.4)) // 아이템 종류와 맞지 않는 면
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("SLOT_NOT_ALLOWED"));
        place(lamp, top(0, 0.8, -2.0, 0))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("SLOT_NOT_ALLOWED"));
        place(lamp, "{\"surface\":\"NOWHERE\",\"x\":0,\"y\":0,\"z\":0}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("SLOT_NOT_ALLOWED"));
        place(lamp, "{\"surface\":\"FLOOR\",\"x\":0}") // 좌표 빠짐
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("SLOT_NOT_ALLOWED"));
        place(lamp, floor(4.5, 0, 0, 0)) // 방 밖
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("SLOT_NOT_ALLOWED"));
        place(lamp, floor(0, 0, 0, 30)) // 45도 단위가 아님
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("SLOT_NOT_ALLOWED"));
        place(itemId("POSTCARD_FRAME"), "{\"surface\":\"WALL\",\"x\":0,\"y\":2,\"z\":-2.4,\"rotation\":45}") // 벽은 회전 없음
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("SLOT_NOT_ALLOWED"));
        place(itemId("POSTCARD_FRAME"), wall(-1.5, 2.2, -2.48)).andExpect(status().isOk());
        place(999_999_999L, floor(0, 0, 0, 0))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));

        mockMvc.perform(get("/api/shelves/me/items").header("Authorization", token))
                .andExpect(jsonPath("$[?(@.code == 'FLOOR_LAMP')].placement").value(org.hamcrest.Matchers.contains((Object) null)));
        mockMvc.perform(get("/api/shelves/me/items").header("Authorization", token))
                .andExpect(jsonPath("$[?(@.code == 'VASE')].placement").value(org.hamcrest.Matchers.contains((Object) null)));
    }

    @Test
    void 다른_사람_서재에도_놓인_아이템이_보인다() throws Exception {
        setMaxReadCount(3);
        place(itemId("FLOOR_LAMP"), floor(0.6, 0, -1.5, 0)).andExpect(status().isOk());
        jdbc.update("UPDATE bookshelf SET is_public = TRUE WHERE member_id = ?", memberId);
        String visitor = bearer(newMember().getId());

        mockMvc.perform(get("/api/shelves/" + shelfId()).header("Authorization", visitor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mine").value(false))
                .andExpect(jsonPath("$.decor.stage").value("DESK"))
                .andExpect(jsonPath("$.decor.placedItems[0].code").value("FLOOR_LAMP"))
                .andExpect(jsonPath("$.decor.placedItems[0].placement.surface").value("FLOOR"))
                .andExpect(jsonPath("$.decor.placedItems[0].placement.x").value(0.6));
        mockMvc.perform(get("/api/shelves/" + shelfId()))
                .andExpect(jsonPath("$.decor.placedItems.length()").value(1));
    }

    // ---------- 도우미 ----------

    private ResultActions place(long itemId, String body) throws Exception {
        return mockMvc.perform(json(put("/api/shelves/me/items/" + itemId + "/placement"), body)
                .header("Authorization", token));
    }

    private static String top(double x, double y, double z, int rotation) {
        return "{\"surface\":\"FURNITURE_TOP\",\"x\":" + x + ",\"y\":" + y + ",\"z\":" + z + ",\"rotation\":" + rotation + "}";
    }

    private static String floor(double x, double y, double z, int rotation) {
        return "{\"surface\":\"FLOOR\",\"x\":" + x + ",\"y\":" + y + ",\"z\":" + z + ",\"rotation\":" + rotation + "}";
    }

    private static String wall(double x, double y, double z) {
        return "{\"surface\":\"WALL\",\"x\":" + x + ",\"y\":" + y + ",\"z\":" + z + "}";
    }

    private long itemId(String code) {
        return jdbc.queryForObject("SELECT id FROM item WHERE code = ?", Long.class, code);
    }

    private Long shelfId() {
        return bookshelfRepository.findByMemberId(memberId).orElseThrow().getId();
    }

    private void setMaxReadCount(int count) {
        jdbc.update("UPDATE bookshelf SET max_read_count = ? WHERE member_id = ?", count, memberId);
    }

    private Member newMember() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        Member member = transactionTemplate.execute(status -> {
            Member saved = memberRepository.save(
                    Member.join("decor-" + suffix + "@test.booktalk", "hash", "decor-" + suffix));
            libraryService.createShelf(saved);
            return saved;
        });
        memberIds.add(member.getId());
        return member;
    }

    private String bearer(Long id) {
        return "Bearer " + tokenProvider.createAccessToken(id, Role.USER);
    }

    private String register(int number, String title) {
        String isbn = testIsbn(number);
        books.put(isbn, book(isbn, title, "꾸미기 저자"));
        return isbn;
    }

    private long add(String isbn, String readStatus) throws Exception {
        String response = mockMvc.perform(json(post("/api/shelves/me/books"),
                        "{\"isbn13\":\"" + isbn + "\",\"readStatus\":\"" + readStatus + "\"}")
                        .header("Authorization", token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JsonPath.<Number>read(response, "$.shelfBookId").longValue();
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
