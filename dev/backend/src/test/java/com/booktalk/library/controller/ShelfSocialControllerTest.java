package com.booktalk.library.controller;

import static com.booktalk.book.BookFixtures.book;
import static com.booktalk.book.BookFixtures.testIsbn;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.booktalk.auth.jwt.JwtTokenProvider;
import com.booktalk.book.client.BookInfo;
import com.booktalk.book.client.BookSearchClient;
import com.booktalk.book.repository.EditionRepository;
import com.booktalk.book.repository.WorkRepository;
import com.booktalk.library.repository.BookshelfRepository;
import com.booktalk.library.repository.ShelfBookRepository;
import com.booktalk.library.service.LibraryService;
import com.booktalk.member.entity.Member;
import com.booktalk.member.entity.Role;
import com.booktalk.member.repository.MemberRepository;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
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
 * 서재 좋아요·방명록 (api-spec.md 5.2). 로컬 MySQL을 쓰고 카카오는 목이다.
 * 만든 회원·서재·좋아요·방명록은 끝날 때 직접 지운다. 테스트 ISBN은 760번대를 쓴다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ShelfSocialControllerTest {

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
    EditionRepository editionRepository;

    @Autowired
    WorkRepository workRepository;

    @Autowired
    TransactionTemplate transactionTemplate;

    @Autowired
    EntityManager entityManager;

    @MockitoBean
    BookSearchClient bookSearchClient;

    private final Map<String, BookInfo> books = new HashMap<>();
    private final List<Long> memberIds = new ArrayList<>();
    private int nextIsbn = 760;

    @BeforeEach
    void setUp() {
        given(bookSearchClient.findByIsbn13(anyString()))
                .willAnswer(inv -> Optional.ofNullable(books.get(inv.<String>getArgument(0))));
    }

    @AfterEach
    void cleanUp() {
        if (!memberIds.isEmpty()) {
            transactionTemplate.executeWithoutResult(status -> {
                String shelvesOfMine = "(select b.id from Bookshelf b where b.member.id in :ids)";
                entityManager.createQuery("delete from Guestbook g where g.writer.id in :ids or g.bookshelf.id in "
                        + shelvesOfMine).setParameter("ids", memberIds).executeUpdate();
                entityManager.createQuery("delete from BookshelfLike l where l.member.id in :ids or l.bookshelf.id in "
                        + shelvesOfMine).setParameter("ids", memberIds).executeUpdate();
                for (Long id : memberIds) {
                    bookshelfRepository.findByMemberId(id).ifPresent(shelf -> {
                        shelfBookRepository.deleteAll(shelfBookRepository.findShelf(shelf.getId()));
                        shelfBookRepository.flush();
                        bookshelfRepository.delete(shelf);
                        bookshelfRepository.flush();
                    });
                    memberRepository.deleteById(id);
                }
            });
        }
        List<Long> workIds = new ArrayList<>();
        for (String isbn : books.keySet()) {
            editionRepository.findWithWorkByIsbn13(isbn).ifPresent(edition -> {
                workIds.add(edition.getWork().getId());
                editionRepository.delete(edition);
            });
        }
        workIds.stream().distinct().forEach(workRepository::deleteById);
    }

    // ---------- 좋아요 ----------

    @Test
    void 좋아요를_누르면_수가_오르고_liked가_true이며_취소하면_되돌아간다() throws Exception {
        Owner owner = newOwner();
        makePublic(owner);
        Owner fan = newOwner();

        mockMvc.perform(post("/api/shelves/{id}/like", owner.shelfId()).header("Authorization", fan.token()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.likeCount").value(1))
                .andExpect(jsonPath("$.liked").value(true));
        mockMvc.perform(get("/api/shelves/{id}", owner.shelfId()).header("Authorization", fan.token()))
                .andExpect(jsonPath("$.liked").value(true))
                .andExpect(jsonPath("$.stats.likeCount").value(1));
        // 비회원·주인에게는 liked가 false
        mockMvc.perform(get("/api/shelves/{id}", owner.shelfId()))
                .andExpect(jsonPath("$.liked").value(false))
                .andExpect(jsonPath("$.stats.likeCount").value(1));
        mockMvc.perform(get("/api/shelves/{id}", owner.shelfId()).header("Authorization", owner.token()))
                .andExpect(jsonPath("$.liked").value(false));

        mockMvc.perform(delete("/api/shelves/{id}/like", owner.shelfId()).header("Authorization", fan.token()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/shelves/{id}", owner.shelfId()).header("Authorization", fan.token()))
                .andExpect(jsonPath("$.liked").value(false))
                .andExpect(jsonPath("$.stats.likeCount").value(0));

        // 누르지 않은 상태에서 취소해도 204, 수는 0 밑으로 내려가지 않는다
        mockMvc.perform(delete("/api/shelves/{id}/like", owner.shelfId()).header("Authorization", fan.token()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/shelves/{id}", owner.shelfId()))
                .andExpect(jsonPath("$.stats.likeCount").value(0));
    }

    @Test
    void 두_번_누르면_409_ALREADY_LIKED_내_서재는_400_SELF_LIKE() throws Exception {
        Owner owner = newOwner();
        makePublic(owner);
        Owner fan = newOwner();

        like(owner, fan).andExpect(status().isCreated());
        like(owner, fan)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_LIKED"));
        like(owner, owner)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SELF_LIKE"));
        mockMvc.perform(get("/api/shelves/{id}", owner.shelfId()))
                .andExpect(jsonPath("$.stats.likeCount").value(1));
    }

    @Test
    void 동시에_눌러도_한_번만_세어진다() throws Exception {
        Owner owner = newOwner();
        makePublic(owner);
        Owner fan = newOwner();

        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            List<Callable<Integer>> tasks = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                tasks.add(() -> like(owner, fan).andReturn().getResponse().getStatus());
            }
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> f : pool.invokeAll(tasks)) {
                statuses.add(f.get());
            }
            assertThat(statuses).containsOnly(201, 409);
            assertThat(statuses).filteredOn(s -> s == 201).hasSize(1);
        } finally {
            pool.shutdown();
        }
        mockMvc.perform(get("/api/shelves/{id}", owner.shelfId()))
                .andExpect(jsonPath("$.stats.likeCount").value(1));
    }

    @Test
    void 좋아요는_회원만_비공개_서재는_403_없는_서재는_404() throws Exception {
        Owner owner = newOwner();   // 비공개
        Owner fan = newOwner();

        mockMvc.perform(post("/api/shelves/{id}/like", owner.shelfId()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_REQUIRED"));
        mockMvc.perform(delete("/api/shelves/{id}/like", owner.shelfId()))
                .andExpect(status().isUnauthorized());
        like(owner, fan)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PRIVATE_SHELF"));
        mockMvc.perform(post("/api/shelves/{id}/like", Long.MAX_VALUE).header("Authorization", fan.token()))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/shelves/{id}/like", Long.MAX_VALUE).header("Authorization", fan.token()))
                .andExpect(status().isNotFound());
    }

    @Test
    void 탐색_좋아요순은_좋아요가_많은_서재가_먼저다() throws Exception {
        Owner one = newOwner();
        addBook(one);
        makePublic(one);
        Owner two = newOwner();
        addBook(two);
        makePublic(two);
        Owner fanA = newOwner();
        Owner fanB = newOwner();

        like(two, fanA).andExpect(status().isCreated());
        like(two, fanB).andExpect(status().isCreated());
        like(one, fanA).andExpect(status().isCreated());

        String response = mockMvc.perform(get("/api/shelves").param("sort", "LIKES").param("size", "50"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<Long> ids = JsonPath.<List<Number>>read(response, "$.items[*].shelfId").stream()
                .map(Number::longValue).toList();
        List<Integer> likes = JsonPath.read(response, "$.items[*].likeCount");
        assertThat(likes).isSortedAccordingTo((a, b) -> b - a);
        if (ids.contains(two.shelfId()) && ids.contains(one.shelfId())) {
            assertThat(ids.indexOf(two.shelfId())).isLessThan(ids.indexOf(one.shelfId()));
        }
        String card = "$.items[?(@.shelfId == " + two.shelfId() + ")].likeCount";
        List<Integer> twoLikes = JsonPath.read(response, card);
        assertThat(twoLikes).allMatch(n -> n == 2);
    }

    // ---------- 방명록 ----------

    @Test
    void 방명록은_최신순_페이지로_보이고_비회원도_읽는다() throws Exception {
        Owner owner = newOwner();
        makePublic(owner);
        Owner guest = newOwner();

        for (int i = 1; i <= 3; i++) {
            mockMvc.perform(write(owner, guest, "  방명록 " + i + "  "))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.content").value("방명록 " + i))
                    .andExpect(jsonPath("$.writer.nickname").value(guest.nickname()))
                    .andExpect(jsonPath("$.deletable").value(true));
        }

        mockMvc.perform(get("/api/shelves/{id}/guestbook", owner.shelfId()).param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].content").value("방명록 3"))
                .andExpect(jsonPath("$.items[1].content").value("방명록 2"))
                .andExpect(jsonPath("$.items[0].deletable").value(false));
        mockMvc.perform(get("/api/shelves/{id}/guestbook", owner.shelfId()).param("size", "2").param("page", "1"))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].content").value("방명록 1"));

        // 주인은 남이 쓴 것도 지울 수 있다
        mockMvc.perform(get("/api/shelves/{id}/guestbook", owner.shelfId()).header("Authorization", owner.token()))
                .andExpect(jsonPath("$.items[0].deletable").value(true));
    }

    @Test
    void 방명록_입력_오류는_400_비회원_작성은_401() throws Exception {
        Owner owner = newOwner();
        makePublic(owner);
        Owner guest = newOwner();

        mockMvc.perform(write(owner, guest, "   "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value("content"));
        mockMvc.perform(write(owner, guest, "가".repeat(301)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(write(owner, guest, "가".repeat(300)))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/shelves/{id}/guestbook", owner.shelfId())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"안녕\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/shelves/{id}/guestbook", owner.shelfId()).param("size", "51"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void 비공개_서재의_방명록은_주인과_관리자만_읽고_쓴다() throws Exception {
        Owner owner = newOwner();   // 비공개
        Owner stranger = newOwner();
        Owner admin = newOwner();
        promoteToAdmin(admin);

        mockMvc.perform(get("/api/shelves/{id}/guestbook", owner.shelfId()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PRIVATE_SHELF"));
        mockMvc.perform(write(owner, stranger, "몰래"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PRIVATE_SHELF"));
        mockMvc.perform(write(owner, owner, "내 방명록"))
                .andExpect(status().isCreated());
        mockMvc.perform(get("/api/shelves/{id}/guestbook", owner.shelfId()).header("Authorization", admin.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].deletable").value(true));
    }

    @Test
    void 방명록은_작성자_서재_주인_관리자만_지운다() throws Exception {
        Owner owner = newOwner();
        makePublic(owner);
        Owner writer = newOwner();
        Owner stranger = newOwner();
        Owner admin = newOwner();
        promoteToAdmin(admin);

        long byWriter = writeAndGetId(owner, writer, "작성자가 지울 글");
        long byOwner = writeAndGetId(owner, writer, "주인이 지울 글");
        long byAdmin = writeAndGetId(owner, writer, "관리자가 지울 글");

        mockMvc.perform(delete("/api/guestbook/{id}", byWriter).header("Authorization", stranger.token()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(delete("/api/guestbook/{id}", byWriter))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(delete("/api/guestbook/{id}", byWriter).header("Authorization", writer.token()))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/guestbook/{id}", byOwner).header("Authorization", owner.token()))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/guestbook/{id}", byAdmin).header("Authorization", admin.token()))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/guestbook/{id}", byWriter).header("Authorization", writer.token()))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/shelves/{id}/guestbook", owner.shelfId()))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    // ---------- 도우미 ----------

    private record Owner(Long memberId, Long shelfId, String nickname, String token) {
    }

    private Owner newOwner() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        Member member = transactionTemplate.execute(status -> {
            Member saved = memberRepository.save(
                    Member.join("social-" + suffix + "@test.booktalk", "hash", "so-" + suffix));
            libraryService.createShelf(saved);
            return saved;
        });
        memberIds.add(member.getId());
        Long shelfId = bookshelfRepository.findByMemberId(member.getId()).orElseThrow().getId();
        return new Owner(member.getId(), shelfId, member.getNickname(),
                "Bearer " + tokenProvider.createAccessToken(member.getId(), Role.USER));
    }

    private void addBook(Owner owner) throws Exception {
        String isbn = testIsbn(nextIsbn++);
        books.put(isbn, book(isbn, "좋아요 책 " + isbn.substring(10), "좋아요 저자"));
        mockMvc.perform(post("/api/shelves/me/books").header("Authorization", owner.token())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"isbn13\":\"" + isbn + "\"}"))
                .andExpect(status().isCreated());
    }

    private void makePublic(Owner owner) throws Exception {
        mockMvc.perform(patch("/api/shelves/me").header("Authorization", owner.token())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"isPublic\":true}"))
                .andExpect(status().isOk());
    }

    private org.springframework.test.web.servlet.ResultActions like(Owner shelfOwner, Owner member) throws Exception {
        return mockMvc.perform(post("/api/shelves/{id}/like", shelfOwner.shelfId())
                .header("Authorization", member.token()));
    }

    private static MockHttpServletRequestBuilder write(Owner shelfOwner, Owner writer, String content) {
        String body = "{\"content\":\"" + content + "\"}";
        return post("/api/shelves/{id}/guestbook", shelfOwner.shelfId()).header("Authorization", writer.token())
                .contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private long writeAndGetId(Owner shelfOwner, Owner writer, String content) throws Exception {
        String response = mockMvc.perform(write(shelfOwner, writer, content))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JsonPath.<Number>read(response, "$.guestbookId").longValue();
    }

    /** 관리자 지정은 API가 없어 SQL로 한다(dev/db/03_make_admin.sql과 같은 일) */
    private void promoteToAdmin(Owner owner) {
        transactionTemplate.executeWithoutResult(status -> entityManager
                .createQuery("update Member m set m.role = :role where m.id = :id")
                .setParameter("role", Role.ADMIN)
                .setParameter("id", owner.memberId())
                .executeUpdate());
    }
}
