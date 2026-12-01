package com.booktalk.notice.controller;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.booktalk.member.entity.Member;
import com.booktalk.member.repository.MemberRepository;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 공지 조회 (api-spec.md 8장): 비회원도 보고, 노출 위치별로 BOTH가 함께 나오며 최신순이다.
 * 공지 작성 API는 관리자 기능에서 만들므로 여기서는 행을 직접 넣고 끝나면 지운다.
 * 로컬 DB에 다른 공지가 있을 수 있어 개수가 아니라 이번 실행 표시(mark)가 붙은 제목으로 확인한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class NoticeControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    MemberRepository memberRepository;

    @Autowired
    JdbcTemplate jdbc;

    Member admin;
    String mark;
    Long homeId;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        admin = memberRepository.saveAndFlush(Member.join("n" + suffix + "@test.booktalk", "hash", "n" + suffix));
        mark = "notice-" + suffix;
        homeId = insert("HOME", 3);
        insert("COMMUNITY", 2);
        insert("BOTH", 1);
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM notice WHERE admin_id = ?", admin.getId());
        jdbc.update("DELETE FROM member WHERE id = ?", admin.getId());
    }

    /** minutesAgo가 작을수록 최근 공지 */
    private Long insert(String display, int minutesAgo) {
        jdbc.update("""
                INSERT INTO notice (admin_id, title, content, display, created_at, updated_at)
                VALUES (?, ?, ?, ?, NOW(6) - INTERVAL ? MINUTE, NOW(6) - INTERVAL ? MINUTE)
                """, admin.getId(), mark + " " + display, display + " 공지 본문\n둘째 줄", display, minutesAgo, minutesAgo);
        return jdbc.queryForObject("SELECT id FROM notice WHERE title = ?", Long.class, mark + " " + display);
    }

    @Test
    void 홈_공지는_HOME과_BOTH만_최신순으로_비회원도_본다() throws Exception {
        mockMvc.perform(get("/api/notices").param("display", "HOME").param("size", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].title").value(hasItem(mark + " HOME")))
                .andExpect(jsonPath("$.items[*].title").value(hasItem(mark + " BOTH")))
                .andExpect(jsonPath("$.items[*].title").value(not(hasItem(mark + " COMMUNITY"))))
                .andExpect(jsonPath("$.items[*].display").value(not(hasItem("COMMUNITY"))))
                .andExpect(jsonPath("$.items[0].content").doesNotExist())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(50))
                .andExpect(jsonPath("$.totalElements").isNumber())
                .andExpect(jsonPath("$.totalPages").isNumber());
    }

    @Test
    void 커뮤니티_공지는_COMMUNITY와_BOTH이고_위치를_빼면_전체() throws Exception {
        mockMvc.perform(get("/api/notices").param("display", "COMMUNITY").param("size", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].title").value(hasItem(mark + " COMMUNITY")))
                .andExpect(jsonPath("$.items[*].title").value(hasItem(mark + " BOTH")))
                .andExpect(jsonPath("$.items[*].title").value(not(hasItem(mark + " HOME"))));
        mockMvc.perform(get("/api/notices").param("size", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].title").value(hasItem(mark + " HOME")))
                .andExpect(jsonPath("$.items[*].title").value(hasItem(mark + " COMMUNITY")));
    }

    @Test
    void 공지_상세는_본문까지_주고_없으면_404() throws Exception {
        mockMvc.perform(get("/api/notices/{id}", homeId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.noticeId").value(homeId))
                .andExpect(jsonPath("$.title").value(mark + " HOME"))
                .andExpect(jsonPath("$.content").value("HOME 공지 본문\n둘째 줄"))
                .andExpect(jsonPath("$.display").value("HOME"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());
        mockMvc.perform(get("/api/notices/{id}", Long.MAX_VALUE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void 위치_값이나_페이지_크기가_틀리면_400() throws Exception {
        mockMvc.perform(get("/api/notices").param("display", "MAIN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        mockMvc.perform(get("/api/notices").param("size", "51"))
                .andExpect(status().isBadRequest());
    }
}
