package com.booktalk.library.controller;

import static com.booktalk.book.BookFixtures.book;
import static com.booktalk.book.BookFixtures.testIsbn;
import static org.assertj.core.api.Assertions.assertThat;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 서재 탐색·다른 사람의 서재(api-spec.md 5.2)와 공개 설정(5.1 PATCH /api/shelves/me).
 * 로컬 MySQL을 쓰고 카카오는 목이다. 담기는 별도 트랜잭션으로 커밋하므로 만든 행은 끝날 때 직접 지운다.
 * 테스트 ISBN은 600번대를 쓴다(MyShelfControllerTest는 500번대).
 */
@SpringBootTest
@AutoConfigureMockMvc
class ShelfControllerTest {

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
    private int nextIsbn = 600;

    @BeforeEach
    void setUp() {
        given(bookSearchClient.findByIsbn13(anyString()))
                .willAnswer(inv -> Optional.ofNullable(books.get(inv.<String>getArgument(0))));
    }

    @AfterEach
    void cleanUp() {
        transactionTemplate.executeWithoutResult(status -> {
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
        List<Long> workIds = new ArrayList<>();
        for (String isbn : books.keySet()) {
            editionRepository.findWithWorkByIsbn13(isbn).ifPresent(edition -> {
                workIds.add(edition.getWork().getId());
                editionRepository.delete(edition);
            });
        }
        workIds.stream().distinct().forEach(workRepository::deleteById);
    }

    // ---------- 공개 설정 ----------

    @Test
    void 공개_설정을_바꾸면_내_서재_정보에_반영되고_빈_요청은_그대로다() throws Exception {
        Owner owner = newOwner();

        mockMvc.perform(patchMe(owner, "{\"isPublic\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isPublic").value(true))
                .andExpect(jsonPath("$.shelfId").value(owner.shelfId()));
        mockMvc.perform(get("/api/shelves/me").header("Authorization", owner.token()))
                .andExpect(jsonPath("$.isPublic").value(true));

        mockMvc.perform(patchMe(owner, "{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isPublic").value(true));

        mockMvc.perform(patchMe(owner, "{\"isPublic\":false}"))
                .andExpect(jsonPath("$.isPublic").value(false));
    }

    @Test
    void 공개_설정은_토큰이_없으면_401() throws Exception {
        mockMvc.perform(patch("/api/shelves/me").contentType(MediaType.APPLICATION_JSON).content("{\"isPublic\":true}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_REQUIRED"));
    }

    // ---------- 서재 탐색 ----------

    @Test
    void 탐색은_공개이면서_책이_있는_서재만_최근_갱신순으로_보이고_책등은_최근_담은_5권이다() throws Exception {
        Owner older = newOwner();
        addBooks(older, 1);
        makePublic(older);

        Owner newer = newOwner();
        List<String> titles = addBooks(newer, 6);
        makePublic(newer);

        Owner hidden = newOwner();
        addBooks(hidden, 1);            // 책은 있지만 비공개
        Owner empty = newOwner();
        makePublic(empty);              // 공개지만 책이 없음

        String response = mockMvc.perform(get("/api/shelves").param("size", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(50))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        List<Number> ids = JsonPath.read(response, "$.items[*].shelfId");
        List<Long> shelfIds = ids.stream().map(Number::longValue).toList();
        assertThat(shelfIds).contains(older.shelfId(), newer.shelfId())
                .doesNotContain(hidden.shelfId(), empty.shelfId());
        assertThat(shelfIds.indexOf(newer.shelfId())).isLessThan(shelfIds.indexOf(older.shelfId()));

        String card = "$.items[?(@.shelfId == " + newer.shelfId() + ")]";
        assertThat(JsonPath.<List<String>>read(response, card + ".nickname")).containsExactly(newer.nickname());
        assertThat(JsonPath.<List<Integer>>read(response, card + ".bookCount")).containsExactly(6);
        assertThat(JsonPath.<List<Integer>>read(response, card + ".likeCount")).containsExactly(0);
        List<String> preview = JsonPath.read(response, card + ".spinePreview[*].title");
        assertThat(preview).containsExactly(titles.get(5), titles.get(4), titles.get(3), titles.get(2), titles.get(1));
        List<String> colors = JsonPath.read(response, card + ".spinePreview[*].spineColor");
        assertThat(colors).allMatch(color -> color.matches("#[0-9A-Fa-f]{6}"));
    }

    @Test
    void 탐색_입력_오류는_400() throws Exception {
        mockMvc.perform(get("/api/shelves").param("sort", "POPULAR"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        mockMvc.perform(get("/api/shelves").param("size", "51"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/shelves").param("page", "-1"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/shelves").param("sort", "LIKES"))
                .andExpect(status().isOk());
    }

    // ---------- 다른 사람의 서재 ----------

    @Test
    void 공개_서재는_비회원도_보고_주인이면_mine이_true다() throws Exception {
        Owner owner = newOwner();
        List<String> titles = addBooks(owner, 2);
        makePublic(owner);

        mockMvc.perform(get("/api/shelves/{id}", owner.shelfId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nickname").value(owner.nickname()))
                .andExpect(jsonPath("$.isPublic").value(true))
                .andExpect(jsonPath("$.stats.bookCount").value(2))
                .andExpect(jsonPath("$.decor.stage").value("DESK"))
                .andExpect(jsonPath("$.liked").value(false))
                .andExpect(jsonPath("$.mine").value(false));
        mockMvc.perform(get("/api/shelves/{id}", owner.shelfId()).header("Authorization", owner.token()))
                .andExpect(jsonPath("$.mine").value(true));

        mockMvc.perform(get("/api/shelves/{id}/books", owner.shelfId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].book.title").value(titles.get(0)))
                .andExpect(jsonPath("$[1].book.title").value(titles.get(1)));
    }

    @Test
    void 비공개_서재는_주인과_관리자만_보고_나머지는_403_PRIVATE_SHELF() throws Exception {
        Owner owner = newOwner();
        addBooks(owner, 1);
        Owner stranger = newOwner();
        Owner admin = newOwner();
        promoteToAdmin(admin);

        for (String path : List.of("/api/shelves/{id}", "/api/shelves/{id}/books")) {
            mockMvc.perform(get(path, owner.shelfId()))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("PRIVATE_SHELF"));
            mockMvc.perform(get(path, owner.shelfId()).header("Authorization", stranger.token()))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("PRIVATE_SHELF"));
            mockMvc.perform(get(path, owner.shelfId()).header("Authorization", owner.token()))
                    .andExpect(status().isOk());
            mockMvc.perform(get(path, owner.shelfId()).header("Authorization", admin.token()))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void 없는_서재는_404() throws Exception {
        mockMvc.perform(get("/api/shelves/{id}", Long.MAX_VALUE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mockMvc.perform(get("/api/shelves/{id}/books", Long.MAX_VALUE))
                .andExpect(status().isNotFound());
    }

    @Test
    void 회원_번호로_서재를_찾으면_비공개여도_번호와_공개_여부만_알려_준다() throws Exception {
        Owner owner = newOwner();

        mockMvc.perform(get("/api/shelves/by-member/{id}", owner.memberId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shelfId").value(owner.shelfId()))
                .andExpect(jsonPath("$.isPublic").value(false));

        makePublic(owner);
        mockMvc.perform(get("/api/shelves/by-member/{id}", owner.memberId()))
                .andExpect(jsonPath("$.isPublic").value(true));
    }

    @Test
    void 없는_회원의_서재_찾기는_404() throws Exception {
        mockMvc.perform(get("/api/shelves/by-member/{id}", Long.MAX_VALUE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    // ---------- 도우미 ----------

    private record Owner(Long memberId, Long shelfId, String nickname, String token) {
    }

    private Owner newOwner() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        Member member = transactionTemplate.execute(status -> {
            Member saved = memberRepository.save(
                    Member.join("explore-" + suffix + "@test.booktalk", "hash", "ex-" + suffix));
            libraryService.createShelf(saved);
            return saved;
        });
        memberIds.add(member.getId());
        Long shelfId = bookshelfRepository.findByMemberId(member.getId()).orElseThrow().getId();
        return new Owner(member.getId(), shelfId, member.getNickname(),
                "Bearer " + tokenProvider.createAccessToken(member.getId(), Role.USER));
    }

    /** 책을 count권 담고 담은 순서대로 제목을 돌려준다 */
    private List<String> addBooks(Owner owner, int count) throws Exception {
        List<String> titles = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String isbn = testIsbn(nextIsbn++);
            String title = "탐색 책 " + isbn.substring(10);
            books.put(isbn, book(isbn, title, "탐색 저자"));
            mockMvc.perform(post("/api/shelves/me/books").header("Authorization", owner.token())
                            .contentType(MediaType.APPLICATION_JSON).content("{\"isbn13\":\"" + isbn + "\"}"))
                    .andExpect(status().isCreated());
            titles.add(title);
        }
        return titles;
    }

    private void makePublic(Owner owner) throws Exception {
        mockMvc.perform(patchMe(owner, "{\"isPublic\":true}")).andExpect(status().isOk());
    }

    /** 관리자 지정은 API가 없어 SQL로 한다(dev/db/03_make_admin.sql과 같은 일) */
    private void promoteToAdmin(Owner owner) {
        transactionTemplate.executeWithoutResult(status -> entityManager
                .createQuery("update Member m set m.role = :role where m.id = :id")
                .setParameter("role", Role.ADMIN)
                .setParameter("id", owner.memberId())
                .executeUpdate());
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder patchMe(
            Owner owner, String body) {
        return patch("/api/shelves/me").header("Authorization", owner.token())
                .contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
