package com.booktalk.report.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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

/**
 * 신고 접수 (api-spec.md 8장): 대화방·게시글·댓글 신고, 중복 409, 없는·지운 대상 404, 입력 검증, 로그인 필요.
 * 대화방 개설이 별도 트랜잭션으로 커밋되므로 롤백하지 않고 만든 행을 끝날 때 지운다(NoteControllerTest와 같은 방식).
 */
@SpringBootTest
@AutoConfigureMockMvc
class ReportControllerTest {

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
    Member writer;
    Member reporter;
    Long roomId;
    Long postId;
    Long commentId;

    @BeforeEach
    void setUp() throws Exception {
        support = new ChatTestSupport(memberRepository, jdbc, bookSearchClient);
        writer = member();
        reporter = member();
        roomId = createdId(send(post("/api/rooms"), writer,
                "{\"isbn13\":\"%s\",\"title\":\"신고 방\"}".formatted(support.registerBook(931, "신고테스트책"))),
                "roomId");
        postId = createdId(send(post("/api/posts"), writer,
                "{\"category\":\"GENERAL\",\"title\":\"신고 대상 글\",\"content\":\"광고\"}"), "postId");
        commentId = createdId(send(post("/api/posts/{id}/comments", postId), writer,
                "{\"content\":\"광고 댓글\"}"), "commentId");
    }

    @AfterEach
    void cleanUp() {
        for (Member member : members) {
            jdbc.update("DELETE FROM report WHERE reporter_id = ?", member.getId());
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
        return "Bearer " + tokenProvider.createAccessToken(member.getId(), Role.USER);
    }

    private ResultActions send(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
            Member member, String body) throws Exception {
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

    private ResultActions report(Member member, String type, Long targetId, String reason, String detail)
            throws Exception {
        String detailJson = detail == null ? "null" : "\"" + detail + "\"";
        return send(post("/api/reports"), member,
                "{\"targetType\":\"%s\",\"targetId\":%d,\"reason\":\"%s\",\"detail\":%s}"
                        .formatted(type, targetId, reason, detailJson));
    }

    @Test
    void 대화방_게시글_댓글을_신고하면_201과_처리_대기_상태를_돌려준다() throws Exception {
        report(reporter, "ROOM", roomId, "ABUSE", null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reportId").isNumber())
                .andExpect(jsonPath("$.targetType").value("ROOM"))
                .andExpect(jsonPath("$.targetId").value(roomId))
                .andExpect(jsonPath("$.reason").value("ABUSE"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());
        report(reporter, "POST", postId, "SPAM", null).andExpect(status().isCreated());
        report(reporter, "COMMENT", commentId, "ETC", "  책과 관계없는 광고 링크  ").andExpect(status().isCreated());

        String detail = jdbc.queryForObject(
                "SELECT detail FROM report WHERE reporter_id = ? AND target_type = 'COMMENT'",
                String.class, reporter.getId());
        org.assertj.core.api.Assertions.assertThat(detail).isEqualTo("책과 관계없는 광고 링크");
    }

    @Test
    void 같은_대상을_다시_신고하면_409_ALREADY_REPORTED이고_다른_회원은_신고할_수_있다() throws Exception {
        report(reporter, "POST", postId, "SPAM", null).andExpect(status().isCreated());
        report(reporter, "POST", postId, "ABUSE", null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_REPORTED"));
        report(member(), "POST", postId, "SPAM", null).andExpect(status().isCreated());
    }

    @Test
    void 없는_대상이나_삭제된_글_댓글은_404() throws Exception {
        report(reporter, "ROOM", Long.MAX_VALUE, "SPAM", null)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));

        send(delete("/api/comments/{id}", commentId), writer, null).andExpect(status().isNoContent());
        report(reporter, "COMMENT", commentId, "SPAM", null).andExpect(status().isNotFound());

        send(delete("/api/posts/{id}", postId), writer, null).andExpect(status().isNoContent());
        report(reporter, "POST", postId, "SPAM", null).andExpect(status().isNotFound());
    }

    @Test
    void 내_글과_댓글은_신고할_수_없고_내_방은_신고할_수_있다() throws Exception {
        report(writer, "POST", postId, "SPAM", null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        report(writer, "COMMENT", commentId, "SPAM", null).andExpect(status().isBadRequest());
        report(writer, "ROOM", roomId, "OFF_TOPIC", null).andExpect(status().isCreated());
    }

    @Test
    void 기타_사유는_내용이_필수이고_입력값이_틀리면_400() throws Exception {
        report(reporter, "POST", postId, "ETC", "   ")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        report(reporter, "POST", postId, "ETC", "가".repeat(501))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("detail"));
        report(reporter, "USER", postId, "SPAM", null).andExpect(status().isBadRequest());
        report(reporter, "POST", postId, "BORING", null).andExpect(status().isBadRequest());
        send(post("/api/reports"), reporter, "{\"targetType\":\"POST\",\"reason\":\"SPAM\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("targetId"));
    }

    @Test
    void 비회원은_401_LOGIN_REQUIRED() throws Exception {
        send(post("/api/reports"), null,
                "{\"targetType\":\"POST\",\"targetId\":%d,\"reason\":\"SPAM\"}".formatted(postId))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_REQUIRED"));
    }
}
