package com.booktalk.chat.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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

/** 방 안의 REST (api-spec.md 4.1): 메시지 이어 불러오기, 참여자 목록, 방 설정 변경·종료(방장). */
@SpringBootTest
@AutoConfigureMockMvc
class ChatRoomInsideControllerTest {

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
    String isbn;
    Member owner;
    Member reader;
    Long roomId;

    @BeforeEach
    void setUp() throws Exception {
        support = new ChatTestSupport(memberRepository, jdbc, bookSearchClient);
        isbn = support.registerBook(903, "방안테스트책");
        owner = support.member();
        reader = support.member();
        String json = mockMvc.perform(post("/api/rooms").header("Authorization", token(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isbn13\":\"%s\",\"title\":\"방 안\",\"tags\":[\"재독\"]}".formatted(isbn)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        roomId = ((Number) JsonPath.read(json, "$.roomId")).longValue();
        mockMvc.perform(post("/api/rooms/{id}/join", roomId).header("Authorization", token(reader)))
                .andExpect(status().isOk());
    }

    @AfterEach
    void cleanUp() {
        support.cleanUp();
    }

    private String token(Member member) {
        return "Bearer " + tokenProvider.createAccessToken(member.getId(), Role.USER);
    }

    private ResultActions messages(Member member, String... params) throws Exception {
        var request = get("/api/rooms/{id}/messages", roomId).header("Authorization", token(member));
        for (int i = 0; i < params.length; i += 2) {
            request.param(params[i], params[i + 1]);
        }
        return mockMvc.perform(request);
    }

    private ResultActions update(Member member, String body) throws Exception {
        return mockMvc.perform(patch("/api/rooms/{id}", roomId).header("Authorization", token(member))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions end(Member member) throws Exception {
        return mockMvc.perform(post("/api/rooms/{id}/end", roomId).header("Authorization", token(member)));
    }

    // ---------- 메시지 ----------

    @Test
    void 메시지는_최근_size건을_오래된_순서로_주고_before로_이어_불러온다() throws Exception {
        for (int i = 1; i <= 5; i++) {
            support.insertTalk(roomId, reader.getId(), "메시지" + i, 10 - i);
        }
        // 저장된 메시지: 개설·입장 시스템 2건 + 일반 5건
        String json = messages(reader, "size", "4")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].content", contains("메시지2", "메시지3", "메시지4", "메시지5")))
                .andExpect(jsonPath("$.items[0].type").value("TALK"))
                .andExpect(jsonPath("$.items[0].sender.nickname").value(reader.getNickname()))
                .andExpect(jsonPath("$.hasNext").value(true))
                .andReturn().getResponse().getContentAsString();
        long oldest = ((Number) JsonPath.read(json, "$.items[0].messageId")).longValue();

        messages(reader, "before", String.valueOf(oldest), "size", "4")
                .andExpect(jsonPath("$.items", hasSize(3)))
                .andExpect(jsonPath("$.items[0].type").value("SYSTEM"))
                .andExpect(jsonPath("$.items[0].sender").doesNotExist())
                .andExpect(jsonPath("$.items[2].content").value("메시지1"))
                .andExpect(jsonPath("$.hasNext").value(false));
    }

    @Test
    void 메시지는_참여_중인_사람과_관리자만_읽는다() throws Exception {
        Member stranger = support.member();
        messages(stranger)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_PARTICIPANT"));

        // 관리자는 참여하지 않아도 읽는다(관리자 여부는 DB 기준)
        jdbc.update("UPDATE member SET role = 'ADMIN' WHERE id = ?", stranger.getId());
        messages(stranger).andExpect(status().isOk());

        // 나간 사람은 읽지 못한다
        mockMvc.perform(post("/api/rooms/{id}/leave", roomId).header("Authorization", token(reader)))
                .andExpect(status().isNoContent());
        messages(reader).andExpect(status().isForbidden());

        mockMvc.perform(get("/api/rooms/{id}/messages", roomId)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/rooms/{id}/messages", Long.MAX_VALUE).header("Authorization", token(owner)))
                .andExpect(status().isNotFound());
        messages(owner, "size", "101")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("size"));
    }

    // ---------- 참여자 ----------

    @Test
    void 참여자_목록은_방장이_먼저이고_나간_사람은_빠진다() throws Exception {
        Member third = support.member();
        mockMvc.perform(post("/api/rooms/{id}/join", roomId).header("Authorization", token(third)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/rooms/{id}/leave", roomId).header("Authorization", token(reader)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/rooms/{id}/participants", roomId).header("Authorization", token(third)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].memberId",
                        contains(owner.getId().intValue(), third.getId().intValue())))
                .andExpect(jsonPath("$[0].owner").value(true))
                .andExpect(jsonPath("$[1].owner").value(false))
                .andExpect(jsonPath("$[1].nickname").value(third.getNickname()));
        mockMvc.perform(get("/api/rooms/{id}/participants", roomId).header("Authorization", token(reader)))
                .andExpect(status().isForbidden());
    }

    // ---------- 방 설정 ----------

    @Test
    void 방장은_보낸_값만_바꾸고_태그는_통째로_바꾼다() throws Exception {
        update(owner, "{\"title\":\" 새 제목 \",\"tags\":[\"재독\",\"#새태그\"]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("새 제목"))
                .andExpect(jsonPath("$.tags", contains("재독", "새태그")))
                .andExpect(jsonPath("$.maxMembers").value(30));
        update(owner, "{\"maxMembers\":2}")
                .andExpect(jsonPath("$.title").value("새 제목"))
                .andExpect(jsonPath("$.tags", contains("재독", "새태그")))
                .andExpect(jsonPath("$.maxMembers").value(2));
        update(owner, "{\"tags\":[]}")
                .andExpect(jsonPath("$.tags", hasSize(0)));
        // 개설·입장 + 설정 변경 3번
        assertThat(support.countSystemMessages(roomId)).isEqualTo(5);
    }

    @Test
    void 방_설정_오류() throws Exception {
        update(reader, "{\"title\":\"남의 방\"}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        update(owner, "{\"maxMembers\":3}").andExpect(status().isOk());
        mockMvc.perform(post("/api/rooms/{id}/join", roomId).header("Authorization", token(support.member())))
                .andExpect(status().isOk());
        update(owner, "{\"maxMembers\":2}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_MAX_MEMBERS"));
        update(owner, "{\"title\":\"   \"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("title"));
        update(owner, "{\"maxMembers\":101}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("maxMembers"));
    }

    // ---------- 종료 ----------

    @Test
    void 방장이_종료하면_참여자는_남아_읽기만_하고_새로_들어올_수_없다() throws Exception {
        end(reader)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        end(owner).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/rooms/{id}", roomId).header("Authorization", token(reader)))
                .andExpect(jsonPath("$.status").value("ENDED"))
                .andExpect(jsonPath("$.joined").value(true))
                .andExpect(jsonPath("$.participantCount").value(2));
        messages(reader)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[2].content").value("방장이 대화방을 종료했습니다."));
        // 참여 중이던 사람의 입장은 그대로 200, 새 사람은 409
        mockMvc.perform(post("/api/rooms/{id}/join", roomId).header("Authorization", token(reader)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/rooms/{id}/join", roomId).header("Authorization", token(support.member())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ROOM_CLOSED"));
        end(owner).andExpect(status().isConflict());
        update(owner, "{\"title\":\"종료 후\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ROOM_CLOSED"));
        assertThat(List.of(support.countSystemMessages(roomId))).containsExactly(3L);
    }
}
