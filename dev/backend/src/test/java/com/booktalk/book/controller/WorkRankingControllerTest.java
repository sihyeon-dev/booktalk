package com.booktalk.book.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.booktalk.book.client.BookSearchClient;
import com.booktalk.chat.ChatTestSupport;
import com.booktalk.chat.dto.RoomCardResponse;
import com.booktalk.chat.dto.RoomCreateRequest;
import com.booktalk.chat.service.ChatRoomService;
import com.booktalk.library.dto.ShelfBookAddRequest;
import com.booktalk.library.entity.ReadStatus;
import com.booktalk.library.service.LibraryService;
import com.booktalk.member.entity.Member;
import com.booktalk.member.repository.MemberRepository;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * "책" 메뉴 첫 화면 목록 GET /api/works/most-talked, /most-read (api-spec.md 3장).
 * 공용 로컬 DB라 다른 데이터가 함께 나올 수 있으므로, 응답에서 이 테스트가 만든 작품만 골라 순서·값을 본다.
 * 캐시는 테스트마다 값이 바뀌므로 0으로 끈다. 테스트 ISBN은 970번대를 쓴다.
 */
@SpringBootTest(properties = "booktalk.book.ranking-cache-ttl=PT0S")
@AutoConfigureMockMvc
class WorkRankingControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    MemberRepository memberRepository;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ChatRoomService chatRoomService;

    @Autowired
    LibraryService libraryService;

    @MockitoBean
    BookSearchClient bookSearchClient;

    ChatTestSupport support;
    final List<Long> shelfMemberIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        support = new ChatTestSupport(memberRepository, jdbc, bookSearchClient);
    }

    @AfterEach
    void cleanUp() {
        // 서재 책이 판본을 가리키므로 서재를 먼저 지우고(완독 이력은 CASCADE), 나머지는 support가 지운다.
        for (Long memberId : shelfMemberIds) {
            jdbc.update("DELETE si FROM shelf_item si JOIN bookshelf s ON s.id = si.bookshelf_id WHERE s.member_id = ?",
                    memberId);
            jdbc.update("DELETE sb FROM shelf_book sb JOIN bookshelf s ON s.id = sb.bookshelf_id WHERE s.member_id = ?",
                    memberId);
            jdbc.update("DELETE FROM bookshelf WHERE member_id = ?", memberId);
        }
        support.cleanUp();
    }

    private Long workIdOf(String isbn) {
        return jdbc.queryForObject("SELECT work_id FROM edition WHERE isbn13 = ?", Long.class, isbn);
    }

    private RoomCardResponse open(String isbn, Member owner) {
        return chatRoomService.create(new RoomCreateRequest(isbn, "순위 테스트 방", List.of(), 30), owner.getId());
    }

    private Member reader() {
        Member member = support.member();
        libraryService.createShelf(member);
        shelfMemberIds.add(member.getId());
        return member;
    }

    private void shelve(Member member, String isbn, ReadStatus status) {
        libraryService.addBook(member.getId(), new ShelfBookAddRequest(isbn, null, status));
    }

    /** 응답 배열에서 받은 작품들만 순서대로 골라낸다 */
    private List<Map<String, Object>> pick(String url, List<Long> workIds) throws Exception {
        String body = mockMvc.perform(get(url).param("size", "20"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<Map<String, Object>> items = JsonPath.read(body, "$");
        assertThat(items).hasSizeLessThanOrEqualTo(20);
        return items.stream()
                .filter(item -> workIds.contains(((Number) item.get("workId")).longValue()))
                .toList();
    }

    @Test
    void 대화가_많은_책은_최근_24시간_일반_메시지_수_순서이고_대표_판본으로_보낸다() throws Exception {
        String first = support.registerBook(971, "순위테스트책가");
        // 같은 제목·저자라 같은 작품의 두 번째 판본이 된다.
        String second = support.registerBook(972, "순위테스트책가");
        String busyIsbn = support.registerBook(973, "순위테스트책나");
        String oldIsbn = support.registerBook(974, "순위테스트책다");
        Member owner = support.member();

        RoomCardResponse a1 = open(first, owner);
        RoomCardResponse a2 = open(second, owner);
        RoomCardResponse busy = open(busyIsbn, owner);
        RoomCardResponse old = open(oldIsbn, owner);
        support.insertTalk(a1.roomId(), owner.getId(), "하나", 5);
        support.insertTalk(a2.roomId(), owner.getId(), "둘", 4);
        support.insertTalk(a2.roomId(), owner.getId(), "옛날", 25 * 60); // 24시간 밖
        for (int i = 0; i < 3; i++) {
            support.insertTalk(busy.roomId(), owner.getId(), "바쁨" + i, 10);
        }
        support.insertTalk(old.roomId(), owner.getId(), "오래전", 30 * 60);

        Long workA = workIdOf(first);
        Long workBusy = workIdOf(busyIsbn);
        Long workOld = workIdOf(oldIsbn);
        assertThat(workIdOf(second)).isEqualTo(workA);

        List<Map<String, Object>> mine = pick("/api/works/most-talked", List.of(workA, workBusy, workOld));

        assertThat(mine).extracting(item -> ((Number) item.get("workId")).longValue())
                .containsExactly(workBusy, workA);
        assertThat(mine).extracting(item -> ((Number) item.get("count")).longValue()).containsExactly(3L, 2L);
        Map<String, Object> cardA = mine.get(1);
        assertThat(cardA.get("isbn13")).isEqualTo(first);
        assertThat(cardA.get("title")).isEqualTo("순위테스트책가");
        assertThat(cardA.get("author")).isEqualTo("테스트저자");
        assertThat(cardA.get("thumbnailUrl")).isEqualTo("https://example.com/cover.jpg");
    }

    @Test
    void 많이_읽은_책은_완독한_회원_수_순서이고_완독이_없는_작품은_빠진다() throws Exception {
        String first = support.registerBook(975, "순위테스트책라");
        String second = support.registerBook(976, "순위테스트책라");
        String oneIsbn = support.registerBook(977, "순위테스트책마");
        String unreadIsbn = support.registerBook(978, "순위테스트책바");
        Member m1 = reader();
        Member m2 = reader();
        Member m3 = reader();

        // m1은 같은 작품의 두 판본을 모두 완독해도 1명으로 센다.
        shelve(m1, first, ReadStatus.DONE);
        shelve(m1, second, ReadStatus.DONE);
        shelve(m2, second, ReadStatus.DONE);
        shelve(m3, oneIsbn, ReadStatus.DONE);
        shelve(m3, unreadIsbn, ReadStatus.READING);

        Long workA = workIdOf(first);
        Long workOne = workIdOf(oneIsbn);
        Long workUnread = workIdOf(unreadIsbn);

        List<Map<String, Object>> mine = pick("/api/works/most-read", List.of(workA, workOne, workUnread));

        assertThat(mine).extracting(item -> ((Number) item.get("workId")).longValue())
                .containsExactly(workA, workOne);
        assertThat(mine).extracting(item -> ((Number) item.get("count")).longValue()).containsExactly(2L, 1L);
        assertThat(mine.get(0).get("isbn13")).isEqualTo(first);
    }

    @Test
    void 비회원도_볼_수_있고_size를_생략하면_10개까지다() throws Exception {
        mockMvc.perform(get("/api/works/most-talked"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(org.hamcrest.Matchers.lessThanOrEqualTo(10)));
        mockMvc.perform(get("/api/works/most-read"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(org.hamcrest.Matchers.lessThanOrEqualTo(10)));
    }

    @Test
    void size가_1에서_20을_벗어나면_400_INVALID_INPUT() throws Exception {
        for (String url : List.of("/api/works/most-talked", "/api/works/most-read")) {
            for (String bad : List.of("0", "21")) {
                mockMvc.perform(get(url).param("size", bad))
                        .andExpect(status().isBadRequest())
                        .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                        .andExpect(jsonPath("$.errors[0].field").value("size"));
            }
            mockMvc.perform(get(url).param("size", "x"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        }
    }
}
