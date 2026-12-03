package com.booktalk.post.controller;

import static com.booktalk.book.BookFixtures.book;
import static com.booktalk.book.BookFixtures.testIsbn;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
import java.util.LinkedHashMap;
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
import tools.jackson.databind.json.JsonMapper;

/**
 * 커뮤니티 API (api-spec.md 7장). 로컬 DB를 쓰므로 테스트마다 롤백한다.
 * 책추천에 쓰는 판본은 별도 트랜잭션으로 커밋되므로 테스트 트랜잭션 전에 저장하고 끝난 뒤 지운다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PostControllerTest {

    private static final String BOOK_ISBN = testIsbn(601);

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
    private String writer;
    private String other;
    /** 다른 데이터와 섞이지 않게 제목에 넣는 값 */
    private String mark;

    @BeforeTransaction
    void saveBook() {
        Edition edition = editionWriter.saveIfAbsent(book(BOOK_ISBN, "post-테스트 추천책 601", "post-저자"));
        workId = edition.getWork().getId();
    }

    @AfterTransaction
    void deleteBook() {
        jdbcTemplate.update("delete from edition where isbn13 = ?", BOOK_ISBN);
        jdbcTemplate.update("delete from work where id = ?", workId);
    }

    @BeforeEach
    void setUp() {
        given(bookSearchClient.findByIsbn13(anyString())).willReturn(Optional.empty());
        writer = newMemberToken();
        other = newMemberToken();
        mark = "post-" + UUID.randomUUID().toString().substring(0, 8);
    }

    // ===== 권한 =====

    @Test
    void 비회원은_목록_상세_댓글을_읽을_수_있고_회원_값은_false다() throws Exception {
        long postId = createPost(writer, mark);
        createComment(other, postId, "좋아요");

        mockMvc.perform(get("/api/posts").param("keyword", mark))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].postId").value(postId))
                .andExpect(jsonPath("$.items[0].nickname").isString())
                .andExpect(jsonPath("$.items[0].writerId").isNumber())
                .andExpect(jsonPath("$.items[0].commentCount").value(1))
                .andExpect(jsonPath("$.items[0].content").doesNotExist())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.size").value(15));
        mockMvc.perform(get("/api/posts/{id}", postId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.liked").value(false))
                .andExpect(jsonPath("$.mine").value(false))
                .andExpect(jsonPath("$.writer.email").doesNotExist());
        mockMvc.perform(get("/api/posts/{id}/comments", postId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].content").value("좋아요"))
                .andExpect(jsonPath("$[0].mine").value(false));
    }

    @Test
    void 토큰_없이_쓰기_요청은_모두_401이다() throws Exception {
        long postId = createPost(writer, mark);

        MockHttpServletRequestBuilder[] requests = {
                post("/api/posts"),
                patch("/api/posts/{id}", postId),
                delete("/api/posts/{id}", postId),
                post("/api/posts/{id}/like", postId),
                post("/api/posts/{id}/comments", postId),
                patch("/api/comments/1"),
                delete("/api/comments/1")
        };
        for (MockHttpServletRequestBuilder request : requests) {
            mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("LOGIN_REQUIRED"));
        }
    }

    @Test
    void 남의_글은_수정_삭제할_수_없고_책도_찾지_않는다() throws Exception {
        long postId = createPost(writer, mark);

        send(patch("/api/posts/{id}", postId), other, postBody("RECOMMEND", mark, "내용", testIsbn(698)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        send(delete("/api/posts/{id}", postId), other, null)
                .andExpect(status().isForbidden());
        verify(bookSearchClient, never()).findByIsbn13(anyString());
    }

    @Test
    void 관리자도_본인_API로는_남의_글과_댓글을_지울_수_없다() throws Exception {
        long postId = createPost(writer, mark);
        long commentId = createComment(writer, postId, "댓글");
        String admin = newMemberToken(Role.ADMIN);

        send(delete("/api/posts/{id}", postId), admin, null).andExpect(status().isForbidden());
        send(delete("/api/comments/{id}", commentId), admin, null).andExpect(status().isForbidden());
    }

    // ===== 작성·상세·수정·삭제 =====

    @Test
    void 일반_글을_쓰면_상세를_부를_때마다_조회_수가_오른다() throws Exception {
        long postId = createPost(writer, "  " + mark + "  ");

        send(get("/api/posts/{id}", postId), writer, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.category").value("GENERAL"))
                .andExpect(jsonPath("$.title").value(mark))
                .andExpect(jsonPath("$.content").value("본문\n둘째 줄"))
                .andExpect(jsonPath("$.book").isEmpty())
                .andExpect(jsonPath("$.viewCount").value(1))
                .andExpect(jsonPath("$.likeCount").value(0))
                .andExpect(jsonPath("$.commentCount").value(0))
                .andExpect(jsonPath("$.mine").value(true))
                .andExpect(jsonPath("$.createdAt").value(
                        org.hamcrest.Matchers.matchesPattern("\\d{4}-\\d\\d-\\d\\dT\\d\\d:\\d\\d:\\d\\d")));
        mockMvc.perform(get("/api/posts/{id}", postId))
                .andExpect(jsonPath("$.viewCount").value(2));
    }

    @Test
    void 책추천_글에는_책_카드가_붙고_일반_글로_바꾸면_떨어진다() throws Exception {
        long postId = createdId(send(post("/api/posts"), writer, postBody("RECOMMEND", mark, "내용", BOOK_ISBN))
                .andExpect(status().isCreated()));

        mockMvc.perform(get("/api/posts/{id}", postId))
                .andExpect(jsonPath("$.book.isbn13").value(BOOK_ISBN))
                .andExpect(jsonPath("$.book.workId").value(workId))
                .andExpect(jsonPath("$.book.title").value("post-테스트 추천책 601"))
                .andExpect(jsonPath("$.book.thumbnailUrl").isString());

        send(patch("/api/posts/{id}", postId), writer, postBody("GENERAL", mark + " 수정", "새 내용", BOOK_ISBN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.postId").value(postId));
        mockMvc.perform(get("/api/posts/{id}", postId))
                .andExpect(jsonPath("$.category").value("GENERAL"))
                .andExpect(jsonPath("$.title").value(mark + " 수정"))
                .andExpect(jsonPath("$.content").value("새 내용"))
                .andExpect(jsonPath("$.book").isEmpty());
        assertThat(jdbcTemplate.queryForObject("select count(*) from post where id = ? and work_id is null", Integer.class,
                postId)).isEqualTo(1);
    }

    @Test
    void 글을_수정해도_조회_추천_댓글_수는_그대로다() throws Exception {
        long postId = createPost(writer, mark);
        mockMvc.perform(get("/api/posts/{id}", postId));
        send(post("/api/posts/{id}/like", postId), other, null).andExpect(status().isCreated());
        createComment(other, postId, "댓글");

        send(patch("/api/posts/{id}", postId), writer, postBody("GENERAL", mark, "고친 내용", null))
                .andExpect(status().isOk());

        send(get("/api/posts/{id}", postId), other, null)
                .andExpect(jsonPath("$.content").value("고친 내용"))
                .andExpect(jsonPath("$.viewCount").value(2))
                .andExpect(jsonPath("$.likeCount").value(1))
                .andExpect(jsonPath("$.commentCount").value(1))
                .andExpect(jsonPath("$.liked").value(true))
                .andExpect(jsonPath("$.mine").value(false));
    }

    @Test
    void 책추천에_ISBN13이_없으면_400_형식이_틀리면_400_없는_책이면_404() throws Exception {
        send(post("/api/posts"), writer, postBody("RECOMMEND", mark, "내용", null))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ISBN13_REQUIRED"));
        send(post("/api/posts"), writer, postBody("RECOMMEND", mark, "내용", " "))
                .andExpect(jsonPath("$.code").value("ISBN13_REQUIRED"));
        send(post("/api/posts"), writer, postBody("RECOMMEND", mark, "내용", "1234567890123"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value("isbn13"));
        send(post("/api/posts"), writer, postBody("RECOMMEND", mark, "내용", testIsbn(699)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void 글_입력_오류는_틀린_칸을_알려_준다() throws Exception {
        assertInvalidField(postBody("GENERAL", "   ", "내용", null), "title");
        assertInvalidField(postBody("GENERAL", "가".repeat(101), "내용", null), "title");
        assertInvalidField(postBody("GENERAL", "제목", " \n ", null), "content");
        assertInvalidField(postBody("GENERAL", "제목", "가".repeat(10001), null), "content");
        assertInvalidField(postBody(null, "제목", "내용", null), "category");
        send(post("/api/posts"), writer, postBody("NOTICE", "제목", "내용", null))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    void 제목_100자와_한글_본문_10000자는_저장된다() throws Exception {
        String title = "가".repeat(100);

        long postId = createdId(send(post("/api/posts"), writer,
                postBody("GENERAL", title, "가".repeat(10000), null))
                .andExpect(status().isCreated()));

        mockMvc.perform(get("/api/posts/{id}", postId))
                .andExpect(jsonPath("$.title").value(title));
    }

    @Test
    void 삭제한_글은_목록에서_빠지고_모든_요청이_404다() throws Exception {
        long postId = createPost(writer, mark);
        long commentId = createComment(writer, postId, "댓글");

        send(delete("/api/posts/{id}", postId), writer, null).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/posts").param("keyword", mark)).andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(get("/api/posts/{id}", postId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mockMvc.perform(get("/api/posts/{id}/comments", postId)).andExpect(status().isNotFound());
        send(post("/api/posts/{id}/comments", postId), writer, Map.of("content", "x"))
                .andExpect(status().isNotFound());
        send(patch("/api/comments/{id}", commentId), writer, Map.of("content", "x"))
                .andExpect(status().isNotFound());
        send(delete("/api/comments/{id}", commentId), writer, null).andExpect(status().isNotFound());
        send(post("/api/posts/{id}/like", postId), other, null).andExpect(status().isNotFound());
        send(patch("/api/posts/{id}", postId), writer, postBody("GENERAL", mark, "x", null))
                .andExpect(status().isNotFound());
        send(delete("/api/posts/{id}", postId), writer, null).andExpect(status().isNotFound());
    }

    @Test
    void 숫자가_아닌_글_번호는_400이다() throws Exception {
        mockMvc.perform(get("/api/posts/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    // ===== 추천 =====

    @Test
    void 추천은_한_번만_된다() throws Exception {
        long postId = createPost(writer, mark);

        send(post("/api/posts/{id}/like", postId), writer, null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.likeCount").value(1))
                .andExpect(jsonPath("$.liked").value(true));
        // 실패한 요청이 올린 숫자가 롤백되는지는 PostServiceStorageTest에서 확인한다.
        send(post("/api/posts/{id}/like", postId), writer, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_LIKED"));
    }

    // ===== 댓글 =====

    @Test
    void 댓글을_쓰고_고치고_지우면_자리만_남는다() throws Exception {
        long postId = createPost(writer, mark);
        long first = createComment(other, postId, "  첫 댓글  ");
        long second = createComment(writer, postId, "둘째 댓글");

        send(patch("/api/comments/{id}", first), other, Map.of("content", "고친 댓글"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("고친 댓글"))
                .andExpect(jsonPath("$.mine").value(true));
        send(delete("/api/comments/{id}", first), other, null).andExpect(status().isNoContent());

        send(get("/api/posts/{id}/comments", postId), other, null)
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].commentId").value(first))
                .andExpect(jsonPath("$[0].deleted").value(true))
                .andExpect(jsonPath("$[0].content").value(""))
                .andExpect(jsonPath("$[0].writer").isEmpty())
                .andExpect(jsonPath("$[0].mine").value(false))
                .andExpect(jsonPath("$[1].commentId").value(second))
                .andExpect(jsonPath("$[1].deleted").value(false));
        mockMvc.perform(get("/api/posts/{id}", postId)).andExpect(jsonPath("$.commentCount").value(1));
        send(delete("/api/comments/{id}", first), other, null).andExpect(status().isNotFound());
        send(patch("/api/comments/{id}", first), other, Map.of("content", "되살리기"))
                .andExpect(status().isNotFound());
    }

    @Test
    void 남의_댓글은_403_없는_댓글과_글은_404() throws Exception {
        long postId = createPost(writer, mark);
        long commentId = createComment(writer, postId, "내 댓글");

        send(patch("/api/comments/{id}", commentId), other, Map.of("content", "x"))
                .andExpect(status().isForbidden());
        send(delete("/api/comments/{id}", commentId), other, null).andExpect(status().isForbidden());
        send(delete("/api/comments/{id}", Long.MAX_VALUE), writer, null).andExpect(status().isNotFound());
        send(post("/api/posts/{id}/comments", Long.MAX_VALUE), writer, Map.of("content", "x"))
                .andExpect(status().isNotFound());
    }

    @Test
    void 댓글은_1자에서_500자까지다() throws Exception {
        long postId = createPost(writer, mark);

        for (String content : new String[] {"   ", "가".repeat(501)}) {
            send(post("/api/posts/{id}/comments", postId), writer, Map.of("content", content))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("content"));
        }
        send(post("/api/posts/{id}/comments", postId), writer, Map.of("content", "가".repeat(500)))
                .andExpect(status().isCreated());
    }

    // ===== 목록 =====

    @Test
    void 전체글은_최신순_인기글은_추천_수_순이다() throws Exception {
        long older = createPost(writer, mark + " 먼저");
        long newer = createPost(writer, mark + " 나중");
        send(post("/api/posts/{id}/like", older), other, null);

        mockMvc.perform(get("/api/posts").param("keyword", mark))
                .andExpect(jsonPath("$.items[0].postId").value(newer));
        mockMvc.perform(get("/api/posts").param("keyword", mark).param("view", "POPULAR"))
                .andExpect(jsonPath("$.items[0].postId").value(older))
                .andExpect(jsonPath("$.items[0].likeCount").value(1));
    }

    @Test
    void 말머리와_검색_대상으로_거른다() throws Exception {
        createdId(send(post("/api/posts"), writer, postBody("GENERAL", "제목만 " + mark + "t", "본문", null)));
        createdId(send(post("/api/posts"), writer,
                postBody("RECOMMEND", "다른 제목", "본문에 " + mark + "c", BOOK_ISBN)));

        assertTotal(Map.of("keyword", mark), 2);
        assertTotal(Map.of("keyword", mark, "searchType", "TITLE"), 1);
        assertTotal(Map.of("keyword", mark + "c"), 1);
        assertTotal(Map.of("keyword", mark + "c", "searchType", "TITLE"), 0);
        assertTotal(Map.of("keyword", mark.toUpperCase()), 2);
        assertTotal(Map.of("keyword", mark, "category", "RECOMMEND"), 1);
        assertTotal(Map.of("keyword", mark, "category", ""), 2);
        assertTotal(Map.of("keyword", mark, "searchType", "WRITER"), 0);
    }

    @Test
    void 작성자_닉네임으로_검색한다() throws Exception {
        long postId = createPost(writer, mark);
        String nickname = jdbcNickname(postId);

        mockMvc.perform(get("/api/posts").param("searchType", "WRITER").param("keyword", nickname))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].postId").value(postId));
    }

    @Test
    void 검색어의_퍼센트와_밑줄은_글자_그대로_찾는다() throws Exception {
        createPost(writer, mark + " 100% 추천");
        createPost(writer, mark + " 100점 추천");
        createPost(writer, mark + " a_b!");

        assertTotal(Map.of("keyword", mark + " 100%"), 1);
        assertTotal(Map.of("keyword", mark + " a_b!"), 1);
        assertTotal(Map.of("keyword", mark + " a%"), 0);
        assertTotal(Map.of("keyword", mark + "_100"), 0);
    }

    @Test
    void 보기_개수만큼_나누고_범위를_넘는_페이지는_비어_있다() throws Exception {
        for (int i = 0; i < 16; i++) {
            createPost(writer, mark + " " + i);
        }

        mockMvc.perform(get("/api/posts").param("keyword", mark))
                .andExpect(jsonPath("$.items.length()").value(15))
                .andExpect(jsonPath("$.totalPages").value(2));
        mockMvc.perform(get("/api/posts").param("keyword", mark).param("page", "1"))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].title").value(mark + " 0"));
        mockMvc.perform(get("/api/posts").param("keyword", mark).param("size", "30"))
                .andExpect(jsonPath("$.items.length()").value(16));
        mockMvc.perform(get("/api/posts").param("keyword", mark).param("page", "9"))
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.totalElements").value(16));
    }

    @Test
    void 목록_요청_값이_범위를_벗어나면_400이다() throws Exception {
        String[][] invalid = {
                {"size", "20"}, {"size", "abc"}, {"page", "-1"}, {"page", "100001"}, {"view", "HOT"},
                {"category", "NOTICE"}, {"searchType", "CONTENT"}, {"keyword", "가".repeat(101)}
        };
        for (String[] param : invalid) {
            mockMvc.perform(get("/api/posts").param(param[0], param[1]))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        }
    }

    // ===== 도우미 =====

    private String newMemberToken() {
        return newMemberToken(Role.USER);
    }

    private String newMemberToken(Role role) {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        Member member = memberRepository.saveAndFlush(
                Member.join("post-" + suffix + "@test.booktalk", "hash", "p" + suffix));
        return tokenProvider.createAccessToken(member.getId(), role);
    }

    private static Map<String, Object> postBody(String category, String title, String content, String isbn13) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("category", category);
        body.put("title", title);
        body.put("content", content);
        body.put("isbn13", isbn13);
        return body;
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String token, Object body) throws Exception {
        request.header("Authorization", "Bearer " + token);
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        }
        return mockMvc.perform(request);
    }

    private long createPost(String token, String title) throws Exception {
        return createdId(send(post("/api/posts"), token, postBody("GENERAL", title, "본문\n둘째 줄", null))
                .andExpect(status().isCreated()));
    }

    private long createdId(ResultActions result) throws Exception {
        String body = result.andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("postId").asLong();
    }

    private long createComment(String token, long postId, String content) throws Exception {
        String body = send(post("/api/posts/{id}/comments", postId), token, Map.of("content", content))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("commentId").asLong();
    }

    private void assertInvalidField(Map<String, Object> body, String field) throws Exception {
        send(post("/api/posts"), writer, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value(field));
    }

    private void assertTotal(Map<String, String> params, int total) throws Exception {
        MockHttpServletRequestBuilder request = get("/api/posts");
        params.forEach(request::param);
        mockMvc.perform(request).andExpect(jsonPath("$.totalElements").value(total));
    }

    private String jdbcNickname(long postId) throws Exception {
        String body = mockMvc.perform(get("/api/posts/{id}", postId)).andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("writer").get("nickname").asString();
    }
}
