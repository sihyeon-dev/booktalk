package com.booktalk.chat.controller;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.booktalk.auth.jwt.JwtTokenProvider;
import com.booktalk.book.client.BookSearchClient;
import com.booktalk.chat.ChatTestSupport;
import com.booktalk.chat.dto.RoomCardResponse;
import com.booktalk.chat.dto.RoomCreateRequest;
import com.booktalk.chat.service.ChatRoomService;
import com.booktalk.member.entity.Member;
import com.booktalk.member.entity.Role;
import com.booktalk.member.repository.MemberRepository;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** 작품의 대화방 목록 GET /api/works/{workId}/rooms (api-spec.md 3장). */
@SpringBootTest
@AutoConfigureMockMvc
class WorkRoomControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtTokenProvider tokenProvider;

    @Autowired
    MemberRepository memberRepository;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ChatRoomService chatRoomService;

    @MockitoBean
    BookSearchClient bookSearchClient;

    ChatTestSupport support;

    @BeforeEach
    void setUp() {
        support = new ChatTestSupport(memberRepository, jdbc, bookSearchClient);
    }

    @AfterEach
    void cleanUp() {
        support.cleanUp();
    }

    private RoomCardResponse open(String isbn, Member owner, String title) {
        return chatRoomService.create(new RoomCreateRequest(isbn, title, List.of(), 30), owner.getId());
    }

    @Test
    void 이_작품의_진행_중인_방만_대화가_활발한_순서로_보여_준다() throws Exception {
        String isbn = support.registerBook(906, "작품방테스트책");
        String other = support.registerBook(907, "다른작품테스트책");
        Member owner = support.member();
        Member visitor = support.member();
        RoomCardResponse quiet = open(isbn, owner, "조용한 방");
        RoomCardResponse busy = open(isbn, visitor, "바쁜 방");
        RoomCardResponse ended = open(isbn, owner, "끝난 방");
        open(other, owner, "다른 작품 방");
        support.insertTalk(busy.roomId(), visitor.getId(), "하나", 3);
        support.insertTalk(busy.roomId(), visitor.getId(), "둘", 2);
        support.insertTalk(quiet.roomId(), owner.getId(), "하나", 1);
        chatRoomService.end(ended.roomId(), owner.getId());
        Long workId = quiet.book().workId();

        mockMvc.perform(get("/api/works/{id}/rooms", workId)
                        .header("Authorization", "Bearer " + tokenProvider.createAccessToken(owner.getId(), Role.USER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].roomId",
                        contains(busy.roomId().intValue(), quiet.roomId().intValue())))
                .andExpect(jsonPath("$.items[0].joined").value(false))
                .andExpect(jsonPath("$.items[1].joined").value(true))
                .andExpect(jsonPath("$.items[1].owner").value(true))
                .andExpect(jsonPath("$.hasNext").value(false));
        mockMvc.perform(get("/api/works/{id}/rooms", workId).param("size", "1"))
                .andExpect(jsonPath("$.items[*].roomId", contains(busy.roomId().intValue())))
                .andExpect(jsonPath("$.items[0].joined").value(false))
                .andExpect(jsonPath("$.hasNext").value(true));
    }

    @Test
    void 없는_작품은_404_범위를_벗어난_size는_400() throws Exception {
        mockMvc.perform(get("/api/works/{id}/rooms", Long.MAX_VALUE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mockMvc.perform(get("/api/works/{id}/rooms", 1L).param("size", "51"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("size"));
    }
}
