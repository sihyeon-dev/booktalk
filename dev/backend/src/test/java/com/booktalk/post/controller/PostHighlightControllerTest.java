package com.booktalk.post.controller;

import static com.booktalk.book.BookFixtures.book;
import static com.booktalk.book.BookFixtures.testIsbn;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.booktalk.auth.jwt.JwtTokenProvider;
import com.booktalk.book.client.BookSearchClient;
import com.booktalk.book.entity.Edition;
import com.booktalk.book.service.EditionWriter;
import com.booktalk.member.entity.Member;
import com.booktalk.member.entity.Role;
import com.booktalk.member.repository.MemberRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.transaction.AfterTransaction;
import org.springframework.test.context.transaction.BeforeTransaction;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 이번 주 인기글(api-spec.md 7장)과 작품의 추천글(api-spec.md 3장). 로컬 DB를 쓰므로 테스트마다 롤백한다.
 * 판본은 별도 트랜잭션으로 커밋되므로 테스트 트랜잭션 전에 저장하고 끝난 뒤 지운다.
 *
 * <p>로컬 DB에 다른 글이 있어도 결과가 흔들리지 않도록, 인기글 테스트는 추천 수를 아주 크게 만들어 맨 위에 오게 한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PostHighlightControllerTest {

    private static final String BOOK_ISBN = testIsbn(671);
    private static final String OTHER_BOOK_ISBN = testIsbn(672);
    private static final int BIG = 900_000_000;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    MemberRepository memberRepository;

    @Autowired
    JwtTokenProvider tokenProvider;

    @Autowired
    EditionWriter editionWriter;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @MockitoBean
    BookSearchClient bookSearchClient;

    private final JsonMapper json = JsonMapper.builder().build();

    private Long workId;
    private Long otherWorkId;
    private String writer;
    private String mark;

    @BeforeTransaction
    void saveBooks() {
        workId = editionWriter.saveIfAbsent(book(BOOK_ISBN, "h3-테스트 추천책 671", "h3-저자")).getWork().getId();
        Edition other = editionWriter.saveIfAbsent(book(OTHER_BOOK_ISBN, "h3-테스트 다른책 672", "h3-다른저자"));
        otherWorkId = other.getWork().getId();
    }

    @AfterTransaction
    void deleteBooks() {
        jdbcTemplate.update("delete from edition where isbn13 in (?, ?)", BOOK_ISBN, OTHER_BOOK_ISBN);
        jdbcTemplate.update("delete from work where id in (?, ?)", workId, otherWorkId);
    }

    @BeforeEach
    void setUp() {
        given(bookSearchClient.findByIsbn13(anyString())).willReturn(Optional.empty());
        writer = newMemberToken();
        mark = "h3-" + UUID.randomUUID().toString().substring(0, 8);
    }

    // ===== 이번 주 인기글 =====

    @Test
    void 인기글은_추천_수가_많은_순이고_같으면_최신순이다() throws Exception {
        long first = createPost("GENERAL", mark + " 1등", null);
        long tiedOlder = createPost("GENERAL", mark + " 동점 먼저", null);
        long tiedNewer = createPost("RECOMMEND", mark + " 동점 나중", BOOK_ISBN);
        setLikes(first, BIG + 2);
        setLikes(tiedOlder, BIG + 1);
        setLikes(tiedNewer, BIG + 1);
        setCreatedAt(tiedOlder, LocalDateTime.now().minusDays(2));

        mockMvc.perform(get("/api/posts/weekly-popular"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].postId").value(first))
                .andExpect(jsonPath("$[0].likeCount").value(BIG + 2))
                .andExpect(jsonPath("$[0].nickname").isString())
                .andExpect(jsonPath("$[0].content").doesNotExist())
                .andExpect(jsonPath("$[1].postId").value(tiedNewer))
                .andExpect(jsonPath("$[1].category").value("RECOMMEND"))
                .andExpect(jsonPath("$[2].postId").value(tiedOlder));
    }

    @Test
    void 인기글은_기본_5개이고_size로_1부터_10까지_정한다() throws Exception {
        for (int i = 0; i < 11; i++) {
            setLikes(createPost("GENERAL", mark + " " + i, null), BIG + i);
        }

        assertThat(popular(null)).hasSize(5);
        assertThat(popular("1")).hasSize(1);
        assertThat(popular("10")).hasSize(10);
        for (String size : List.of("0", "11", "abc")) {
            mockMvc.perform(get("/api/posts/weekly-popular").param("size", size))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        }
    }

    @Test
    void 인기글에서_7일보다_오래된_글_추천_0개인_글_삭제한_글은_빠진다() throws Exception {
        long recent = createPost("GENERAL", mark + " 이번 주", null);
        long old = createPost("GENERAL", mark + " 지난주", null);
        long noLike = createPost("GENERAL", mark + " 추천 없음", null);
        long deleted = createPost("GENERAL", mark + " 삭제", null);
        setLikes(recent, BIG);
        setLikes(old, BIG + 3);
        setLikes(deleted, BIG + 2);
        setCreatedAt(old, LocalDateTime.now().minusDays(7).minusMinutes(1));
        send(delete("/api/posts/{id}", deleted), writer).andExpect(status().isNoContent());

        List<Long> ids = popular("10");
        assertThat(ids).contains(recent).doesNotContain(old, noLike, deleted);
        assertThat(ids.get(0)).isEqualTo(recent);
    }

    @Test
    void 비회원도_인기글을_볼_수_있고_weekly_popular는_글_번호로_읽지_않는다() throws Exception {
        mockMvc.perform(get("/api/posts/weekly-popular"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    // ===== 작품의 추천글 =====

    @Test
    void 작품의_추천글은_그_작품의_책추천_글만_최신순이다() throws Exception {
        long older = createPost("RECOMMEND", mark + " 먼저", BOOK_ISBN);
        long newer = createPost("RECOMMEND", mark + " 나중", BOOK_ISBN);
        createPost("RECOMMEND", mark + " 다른 책", OTHER_BOOK_ISBN);
        createPost("GENERAL", mark + " 일반", null);
        long deleted = createPost("RECOMMEND", mark + " 삭제", BOOK_ISBN);
        setCreatedAt(older, LocalDateTime.now().minusDays(30));
        send(delete("/api/posts/{id}", deleted), writer).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/works/{workId}/posts", workId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].postId").value(newer))
                .andExpect(jsonPath("$.items[0].category").value("RECOMMEND"))
                .andExpect(jsonPath("$.items[0].nickname").isString())
                .andExpect(jsonPath("$.items[1].postId").value(older))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.hasNext").value(false));
    }

    @Test
    void 작품의_추천글은_무한_스크롤로_넘긴다() throws Exception {
        for (int i = 0; i < 3; i++) {
            createPost("RECOMMEND", mark + " " + i, BOOK_ISBN);
        }

        mockMvc.perform(get("/api/works/{workId}/posts", workId).param("size", "2"))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.hasNext").value(true));
        mockMvc.perform(get("/api/works/{workId}/posts", workId).param("size", "2").param("page", "1"))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.hasNext").value(false));
    }

    @Test
    void 추천글이_없는_작품은_빈_목록이고_없는_작품은_404다() throws Exception {
        mockMvc.perform(get("/api/works/{workId}/posts", otherWorkId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.hasNext").value(false));
        mockMvc.perform(get("/api/works/{workId}/posts", Long.MAX_VALUE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void 작품의_추천글_요청_값이_범위를_벗어나면_400이다() throws Exception {
        for (Map<String, String> params : List.of(Map.of("page", "-1"), Map.of("size", "0"), Map.of("size", "51"))) {
            MockHttpServletRequestBuilder request = get("/api/works/{workId}/posts", workId);
            params.forEach(request::param);
            mockMvc.perform(request)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        }
        mockMvc.perform(get("/api/works/abc/posts")).andExpect(status().isBadRequest());
    }

    // ===== 도움 =====

    private List<Long> popular(String size) throws Exception {
        MockHttpServletRequestBuilder request = get("/api/posts/weekly-popular");
        if (size != null) {
            request.param("size", size);
        }
        String body = mockMvc.perform(request).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<Long> ids = new ArrayList<>();
        for (JsonNode item : json.readTree(body)) {
            ids.add(item.get("postId").asLong());
        }
        return ids;
    }

    private void setLikes(long postId, int likes) {
        jdbcTemplate.update("update post set like_count = ? where id = ?", likes, postId);
    }

    private void setCreatedAt(long postId, LocalDateTime createdAt) {
        jdbcTemplate.update("update post set created_at = ? where id = ?", createdAt, postId);
    }

    private String newMemberToken() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        Member member = memberRepository.saveAndFlush(
                Member.join("h3-" + suffix + "@test.booktalk", "hash", "h" + suffix));
        return tokenProvider.createAccessToken(member.getId(), Role.USER);
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String token) throws Exception {
        return mockMvc.perform(request.header("Authorization", "Bearer " + token));
    }

    private long createPost(String category, String title, String isbn13) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("category", category);
        body.put("title", title);
        body.put("content", "본문");
        body.put("isbn13", isbn13);
        MockHttpServletRequestBuilder request = post("/api/posts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body));
        String response = send(request, writer)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("postId").asLong();
    }
}
