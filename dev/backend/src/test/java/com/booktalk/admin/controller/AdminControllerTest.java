package com.booktalk.admin.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.booktalk.auth.jwt.JwtTokenProvider;
import com.booktalk.book.client.BookSearchClient;
import com.booktalk.chat.ChatTestSupport;
import com.booktalk.member.entity.Member;
import com.booktalk.member.entity.Role;
import com.booktalk.member.repository.MemberRepository;
import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.List;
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

/**
 * 관리자 API (api-spec.md 9장): 권한(비회원 401, 일반 회원 403), 신고 목록·처리·반려, 글·댓글 삭제, 방 폐쇄,
 * 회원·글·댓글·방 표 조회. 대화방 개설이 별도 트랜잭션으로 커밋되므로 롤백하지 않고 만든 행을 끝날 때 지운다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AdminControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtTokenProvider tokenProvider;

    @Autowired
    MemberRepository memberRepository;

    @Autowired
    JdbcTemplate jdbc;

    @MockitoBean
    BookSearchClient bookSearchClient;

    ChatTestSupport support;
    final List<Member> members = new ArrayList<>();
    Member admin;
    Member writer;
    Member reporterA;
    Member reporterB;
    Long roomId;
    Long postId;
    Long commentId;

    @BeforeEach
    void setUp() throws Exception {
        support = new ChatTestSupport(memberRepository, jdbc, bookSearchClient);
        admin = member();
        jdbc.update("UPDATE member SET role = 'ADMIN' WHERE id = ?", admin.getId());
        writer = member();
        reporterA = member();
        reporterB = member();
        roomId = createdId(send(post("/api/rooms"), writer,
                "{\"isbn13\":\"%s\",\"title\":\"관리 방 %s\"}".formatted(support.registerBook(941, "관리테스트책"),
                        support.runId)), "roomId");
        postId = createdId(send(post("/api/posts"), writer,
                "{\"category\":\"GENERAL\",\"title\":\"관리 글 %s\",\"content\":\"광고\"}".formatted(support.runId)),
                "postId");
        commentId = createdId(send(post("/api/posts/{id}/comments", postId), writer,
                "{\"content\":\"관리 댓글 %s\"}".formatted(support.runId)), "commentId");
    }

    @AfterEach
    void cleanUp() {
        for (Member member : members) {
            jdbc.update("DELETE FROM report WHERE reporter_id = ? OR processed_by = ?", member.getId(), member.getId());
        }
        for (Member member : members) {
            jdbc.update("DELETE FROM comment WHERE member_id = ?", member.getId());
            jdbc.update("DELETE FROM post WHERE member_id = ?", member.getId());
        }
        support.cleanUp();
    }

    private Member member() {
        Member member = support.member();
        members.add(member);
        return member;
    }

    private String token(Member member) {
        Role role = member == admin ? Role.ADMIN : Role.USER;
        return "Bearer " + tokenProvider.createAccessToken(member.getId(), role);
    }

    private ResultActions send(MockHttpServletRequestBuilder request, Member member, String body) throws Exception {
        if (member != null) {
            request.header("Authorization", token(member));
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request);
    }

    private Long createdId(ResultActions result, String field) throws Exception {
        String json = result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$." + field)).longValue();
    }

    private Long report(Member member, String type, Long targetId) throws Exception {
        return createdId(send(post("/api/reports"), member,
                "{\"targetType\":\"%s\",\"targetId\":%d,\"reason\":\"SPAM\"}".formatted(type, targetId)), "reportId");
    }

    private String reportStatus(Long reportId) {
        return jdbc.queryForObject("SELECT status FROM report WHERE id = ?", String.class, reportId);
    }

    @Test
    void 비회원은_401_일반_회원은_403이다() throws Exception {
        send(get("/api/admin/reports"), null, null).andExpect(status().isUnauthorized());
        send(get("/api/admin/reports"), writer, null)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        send(delete("/api/admin/posts/{id}", postId), writer, null).andExpect(status().isForbidden());
    }

    @Test
    void 신고_목록은_대상_요약과_같은_대상_신고_수를_준다() throws Exception {
        report(reporterA, "POST", postId);
        report(reporterB, "POST", postId);
        report(reporterA, "ROOM", roomId);

        send(get("/api/admin/reports").param("targetType", "POST").param("size", "50"), admin, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.targetId == %d)].target.text".formatted(postId))
                        .value(org.hamcrest.Matchers.everyItem(
                                org.hamcrest.Matchers.is("관리 글 " + support.runId))))
                .andExpect(jsonPath("$.items[?(@.targetId == %d)].sameTargetCount".formatted(postId))
                        .value(org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.is(2))))
                .andExpect(jsonPath("$.items[?(@.targetId == %d)].target.state".formatted(postId))
                        .value(org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.is("ACTIVE"))))
                .andExpect(jsonPath("$.items[*].targetType")
                        .value(org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.is("POST"))));
    }

    @Test
    void 글_신고를_처리하면_글이_지워지고_같은_대상_신고가_모두_처리_완료가_된다() throws Exception {
        Long first = report(reporterA, "POST", postId);
        Long second = report(reporterB, "POST", postId);

        send(post("/api/admin/reports/{id}/resolve", first), admin, null).andExpect(status().isNoContent());

        assertThat(reportStatus(first)).isEqualTo("RESOLVED");
        assertThat(reportStatus(second)).isEqualTo("RESOLVED");
        assertThat(jdbc.queryForObject("SELECT processed_by FROM report WHERE id = ?", Long.class, second))
                .isEqualTo(admin.getId());
        send(get("/api/posts/{id}", postId), null, null).andExpect(status().isNotFound());
        // 이미 처리된 신고는 다시 처리·반려할 수 없다
        send(post("/api/admin/reports/{id}/resolve", second), admin, null).andExpect(status().isBadRequest());
        send(post("/api/admin/reports/{id}/reject", second), admin, null).andExpect(status().isBadRequest());
    }

    @Test
    void 반려는_그_신고_한_건만_바꾸고_대상은_그대로_둔다() throws Exception {
        Long first = report(reporterA, "COMMENT", commentId);
        Long second = report(reporterB, "COMMENT", commentId);

        send(post("/api/admin/reports/{id}/reject", first), admin, null).andExpect(status().isNoContent());

        assertThat(reportStatus(first)).isEqualTo("REJECTED");
        assertThat(reportStatus(second)).isEqualTo("PENDING");
        assertThat(jdbc.queryForObject("SELECT deleted_at IS NULL FROM comment WHERE id = ?", Boolean.class,
                commentId)).isTrue();
    }

    @Test
    void 댓글_신고를_처리하면_댓글이_지워지고_글의_댓글_수가_줄어든다() throws Exception {
        Long reportId = report(reporterA, "COMMENT", commentId);

        send(post("/api/admin/reports/{id}/resolve", reportId), admin, null).andExpect(status().isNoContent());

        assertThat(jdbc.queryForObject("SELECT deleted_at IS NOT NULL FROM comment WHERE id = ?", Boolean.class,
                commentId)).isTrue();
        assertThat(jdbc.queryForObject("SELECT comment_count FROM post WHERE id = ?", Integer.class, postId))
                .isZero();
        // 이미 지운 댓글을 다시 지워도 성공하고 댓글 수는 한 번만 줄어든다
        send(delete("/api/admin/comments/{id}", commentId), admin, null).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("SELECT comment_count FROM post WHERE id = ?", Integer.class, postId))
                .isZero();
    }

    @Test
    void 방을_폐쇄하면_CLOSED가_되고_시스템_메시지와_신고_처리가_함께_된다() throws Exception {
        Long reportId = report(reporterA, "ROOM", roomId);
        long before = support.countSystemMessages(roomId);

        send(post("/api/admin/rooms/{id}/close", roomId), admin, null).andExpect(status().isNoContent());

        assertThat(jdbc.queryForObject("SELECT status FROM chat_room WHERE id = ?", String.class, roomId))
                .isEqualTo("CLOSED");
        assertThat(support.countSystemMessages(roomId)).isEqualTo(before + 1);
        assertThat(reportStatus(reportId)).isEqualTo("RESOLVED");
        // 다시 폐쇄해도 성공하고 시스템 메시지는 늘지 않는다
        send(post("/api/admin/rooms/{id}/close", roomId), admin, null).andExpect(status().isNoContent());
        assertThat(support.countSystemMessages(roomId)).isEqualTo(before + 1);
    }

    @Test
    void 글을_직접_지우면_대기_중_신고도_처리되고_없는_대상은_404다() throws Exception {
        Long reportId = report(reporterA, "POST", postId);

        send(delete("/api/admin/posts/{id}", postId), admin, null).andExpect(status().isNoContent());

        assertThat(reportStatus(reportId)).isEqualTo("RESOLVED");
        send(delete("/api/admin/posts/{id}", 999_999_999L), admin, null).andExpect(status().isNotFound());
        send(delete("/api/admin/comments/{id}", 999_999_999L), admin, null).andExpect(status().isNotFound());
        send(post("/api/admin/rooms/{id}/close", 999_999_999L), admin, null).andExpect(status().isNotFound());
        send(post("/api/admin/reports/{id}/resolve", 999_999_999L), admin, null).andExpect(status().isNotFound());
    }

    @Test
    void 표_조회는_검색어로_찾고_삭제된_글도_포함한다() throws Exception {
        send(delete("/api/admin/posts/{id}", postId), admin, null).andExpect(status().isNoContent());

        send(get("/api/admin/members").param("keyword", writer.getNickname()), admin, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].email").value(writer.getEmail()))
                .andExpect(jsonPath("$.items[0].role").value("USER"));
        send(get("/api/admin/posts").param("keyword", support.runId), admin, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].postId").value(postId))
                .andExpect(jsonPath("$.items[0].writerNickname").value(writer.getNickname()))
                .andExpect(jsonPath("$.items[0].deletedAt").isNotEmpty());
        send(get("/api/admin/comments").param("keyword", support.runId), admin, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].commentId").value(commentId))
                .andExpect(jsonPath("$.items[0].postTitle").value("관리 글 " + support.runId));
        send(get("/api/admin/rooms").param("keyword", support.runId).param("status", "OPEN"), admin, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].roomId").value(roomId))
                .andExpect(jsonPath("$.items[0].ownerNickname").value(writer.getNickname()))
                .andExpect(jsonPath("$.items[0].participantCount").value(1))
                .andExpect(jsonPath("$.items[0].bookTitle").value("관리테스트책"));
        send(get("/api/admin/rooms").param("keyword", support.runId).param("status", "CLOSED"), admin, null)
                .andExpect(jsonPath("$.totalElements").value(0));
        send(get("/api/admin/members").param("size", "51"), admin, null).andExpect(status().isBadRequest());
    }
}
