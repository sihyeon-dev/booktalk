package com.booktalk.admin.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.booktalk.auth.jwt.JwtTokenProvider;
import com.booktalk.member.entity.Member;
import com.booktalk.member.entity.Role;
import com.booktalk.member.repository.MemberRepository;
import com.jayway.jsonpath.JsonPath;
import java.sql.Timestamp;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * 관리자 공지 관리 (api-spec.md 9장): 권한, 작성·수정·삭제, 입력 검사, 공개 조회(8장)에 반영되는지.
 * 로컬 DB에 다른 공지가 있을 수 있어 이번 실행 표시(mark)가 붙은 제목으로 확인하고, 끝나면 만든 행을 지운다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AdminNoticeControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtTokenProvider tokenProvider;

    @Autowired
    MemberRepository memberRepository;

    @Autowired
    JdbcTemplate jdbc;

    Member admin;
    Member user;
    String mark;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        admin = memberRepository.saveAndFlush(Member.join("na" + suffix + "@test.booktalk", "hash", "na" + suffix));
        jdbc.update("UPDATE member SET role = 'ADMIN' WHERE id = ?", admin.getId());
        user = memberRepository.saveAndFlush(Member.join("nu" + suffix + "@test.booktalk", "hash", "nu" + suffix));
        mark = "admin-notice-" + suffix;
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM notice WHERE admin_id IN (?, ?)", admin.getId(), user.getId());
        jdbc.update("DELETE FROM member WHERE id IN (?, ?)", admin.getId(), user.getId());
    }

    private ResultActions send(MockHttpServletRequestBuilder request, Member member, String body) throws Exception {
        if (member != null) {
            Role role = member == admin ? Role.ADMIN : Role.USER;
            request.header("Authorization", "Bearer " + tokenProvider.createAccessToken(member.getId(), role));
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request);
    }

    private String body(String title, String content, String display) {
        return "{\"title\":\"%s\",\"content\":\"%s\",\"display\":\"%s\"}".formatted(title, content, display);
    }

    private Long create(String title, String display) throws Exception {
        String json = send(post("/api/admin/notices"), admin, body(title, "본문", display))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.noticeId")).longValue();
    }

    @Test
    void 비회원은_401_일반_회원은_403이다() throws Exception {
        String body = body(mark, "본문", "HOME");
        send(post("/api/admin/notices"), null, body).andExpect(status().isUnauthorized());
        send(post("/api/admin/notices"), user, body)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        Long noticeId = create(mark, "HOME");
        send(patch("/api/admin/notices/{id}", noticeId), user, body).andExpect(status().isForbidden());
        send(delete("/api/admin/notices/{id}", noticeId), user, null).andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notice WHERE admin_id = ?", Integer.class, user.getId()))
                .isZero();
    }

    @Test
    void 작성하면_201과_상세를_주고_노출_위치대로_공개_목록에_나온다() throws Exception {
        send(post("/api/admin/notices"), admin, body("  " + mark + " 홈  ", "  첫 줄\\n둘째 줄  ", "HOME"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.noticeId").isNumber())
                .andExpect(jsonPath("$.title").value(mark + " 홈"))
                .andExpect(jsonPath("$.content").value("첫 줄\n둘째 줄"))
                .andExpect(jsonPath("$.display").value("HOME"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());
        create(mark + " 커뮤니티", "COMMUNITY");
        create(mark + " 둘다", "BOTH");

        mockMvc.perform(get("/api/notices").param("display", "HOME").param("size", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].title").value(hasItem(mark + " 홈")))
                .andExpect(jsonPath("$.items[*].title").value(hasItem(mark + " 둘다")))
                .andExpect(jsonPath("$.items[*].title").value(not(hasItem(mark + " 커뮤니티"))));
        assertThat(jdbc.queryForObject("SELECT admin_id FROM notice WHERE title = ?", Long.class, mark + " 홈"))
                .isEqualTo(admin.getId());
    }

    @Test
    void 입력이_틀리면_400과_칸_이름을_준다() throws Exception {
        send(post("/api/admin/notices"), admin, body("   ", "본문", "HOME"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value("title"));
        send(post("/api/admin/notices"), admin, body("가".repeat(101), "본문", "HOME"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("title"));
        send(post("/api/admin/notices"), admin, body(mark, "", "HOME"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("content"));
        send(post("/api/admin/notices"), admin, "{\"title\":\"%s\",\"content\":\"본문\"}".formatted(mark))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("display"));
        send(post("/api/admin/notices"), admin, body(mark, "본문", "MAIN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notice WHERE admin_id = ?", Integer.class, admin.getId()))
                .isZero();
    }

    @Test
    void 수정하면_세_칸이_바뀌고_수정_시각이_갱신된다() throws Exception {
        Long noticeId = create(mark + " 처음", "HOME");
        jdbc.update("UPDATE notice SET created_at = NOW(6) - INTERVAL 1 HOUR, updated_at = NOW(6) - INTERVAL 1 HOUR"
                + " WHERE id = ?", noticeId);
        Timestamp before = jdbc.queryForObject("SELECT updated_at FROM notice WHERE id = ?", Timestamp.class, noticeId);

        String json = send(patch("/api/admin/notices/{id}", noticeId), admin,
                body(mark + " 고침", "고친 본문", "COMMUNITY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.noticeId").value(noticeId))
                .andExpect(jsonPath("$.title").value(mark + " 고침"))
                .andExpect(jsonPath("$.content").value("고친 본문"))
                .andExpect(jsonPath("$.display").value("COMMUNITY"))
                .andReturn().getResponse().getContentAsString();
        String createdAt = JsonPath.read(json, "$.createdAt");
        String updatedAt = JsonPath.read(json, "$.updatedAt");
        assertThat(updatedAt).isNotEqualTo(createdAt);
        Timestamp after = jdbc.queryForObject("SELECT updated_at FROM notice WHERE id = ?", Timestamp.class, noticeId);
        assertThat(after).isAfter(before);

        mockMvc.perform(get("/api/notices/{id}", noticeId))
                .andExpect(jsonPath("$.title").value(mark + " 고침"))
                .andExpect(jsonPath("$.display").value("COMMUNITY"));
        mockMvc.perform(get("/api/notices").param("display", "HOME").param("size", "50"))
                .andExpect(jsonPath("$.items[*].title").value(not(hasItem(mark + " 고침"))));
    }

    @Test
    void 삭제하면_204이고_다시_조회하면_404다() throws Exception {
        Long noticeId = create(mark + " 지울 공지", "BOTH");
        send(delete("/api/admin/notices/{id}", noticeId), admin, null).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/notices/{id}", noticeId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notice WHERE id = ?", Integer.class, noticeId)).isZero();
    }

    @Test
    void 없는_공지를_수정하거나_삭제하면_404다() throws Exception {
        send(patch("/api/admin/notices/{id}", 999_999_999L), admin, body(mark, "본문", "HOME"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        send(delete("/api/admin/notices/{id}", 999_999_999L), admin, null)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }
}
