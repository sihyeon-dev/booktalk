package com.booktalk.note.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.booktalk.auth.jwt.JwtTokenProvider;
import com.booktalk.book.client.BookSearchClient;
import com.booktalk.chat.ChatTestSupport;
import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;
import com.booktalk.member.entity.Member;
import com.booktalk.member.entity.Role;
import com.booktalk.member.repository.MemberRepository;
import com.booktalk.note.client.RereadGuideClient;
import com.booktalk.note.client.RereadGuideContent;
import com.booktalk.note.client.RereadGuidePrompt;
import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 재독 가이드 (api-spec.md 6장): 조회, 만들기·다시 만들기, AI 실패·한도, 권한.
 * AI는 대역(RereadGuideClient 목)으로 바꿔 실제 Gemini를 부르지 않는다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class RereadGuideControllerTest {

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

    @MockitoBean
    RereadGuideClient guideClient;

    ChatTestSupport support;
    final List<Member> members = new ArrayList<>();
    Member reader;
    Member other;
    Long workId;

    static final RereadGuideContent FIRST = new RereadGuideContent(
            List.of(new RereadGuideContent.Perspective("관계", "여우와의 관계를 다시 본다."),
                    new RereadGuideContent.Perspective("어른", "어른들의 별을 지금의 나와 견준다.")),
            "천천히 한 장씩 읽고 마음에 남는 문장을 적는다.",
            List.of("길들인다는 것은 무엇일까?", "나의 장미는 누구일까?"));

    static final RereadGuideContent SECOND = new RereadGuideContent(
            List.of(new RereadGuideContent.Perspective("시간", "장미에게 쓴 시간을 본다.")),
            "소리 내어 읽는다.",
            List.of("다시 만든 질문"));

    @BeforeEach
    void setUp() throws Exception {
        support = new ChatTestSupport(memberRepository, jdbc, bookSearchClient);
        reader = member();
        other = member();
        Long roomId = openRoom(reader, support.registerBook(951, "재독테스트책"));
        workId = jdbc.queryForObject("SELECT work_id FROM chat_room WHERE id = ?", Long.class, roomId);
    }

    @AfterEach
    void cleanUp() {
        // reread_guide·reading_note가 회원·작품을 참조하므로 먼저 지운다.
        for (Member member : members) {
            jdbc.update("DELETE FROM reread_guide WHERE member_id = ?", member.getId());
            jdbc.update("DELETE FROM reading_note WHERE member_id = ?", member.getId());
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

    private Long openRoom(Member owner, String isbn) throws Exception {
        String json = mockMvc.perform(post("/api/rooms").header("Authorization", token(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isbn13\":\"%s\",\"title\":\"재독 방\"}".formatted(isbn)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.roomId")).longValue();
    }

    private ResultActions getGuide(Member member, Long work) throws Exception {
        return mockMvc.perform(get("/api/works/{workId}/reread-guide", work).header("Authorization", token(member)));
    }

    private ResultActions generate(Member member, Long work) throws Exception {
        return mockMvc.perform(post("/api/works/{workId}/reread-guide", work).header("Authorization", token(member)));
    }

    private void writeNote(Member member, String body) throws Exception {
        mockMvc.perform(post("/api/notes").header("Authorization", token(member))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
    }

    // ---------- 조회·만들기 ----------

    @Test
    void 만들기_전에는_404이고_만들면_저장되어_조회된다() throws Exception {
        getGuide(reader, workId).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
        given(guideClient.generate(any())).willReturn(FIRST);

        generate(reader, workId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.workId").value(workId))
                .andExpect(jsonPath("$.perspectives", org.hamcrest.Matchers.hasSize(2)))
                .andExpect(jsonPath("$.perspectives[0].title").value("관계"))
                .andExpect(jsonPath("$.howToRead").value("천천히 한 장씩 읽고 마음에 남는 문장을 적는다."))
                .andExpect(jsonPath("$.questions[1]").value("나의 장미는 누구일까?"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());

        getGuide(reader, workId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perspectives[1].description").value("어른들의 별을 지금의 나와 견준다."))
                .andExpect(jsonPath("$.questions[0]").value("길들인다는 것은 무엇일까?"));
        // 다른 회원에게는 보이지 않는다
        getGuide(other, workId).andExpect(status().isNotFound());
    }

    @Test
    void 다시_만들면_같은_줄을_덮어쓰고_시각이_바뀐다() throws Exception {
        given(guideClient.generate(any())).willReturn(FIRST, SECOND);
        String first = generate(reader, workId).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Thread.sleep(5);

        String second = generate(reader, workId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perspectives", org.hamcrest.Matchers.hasSize(1)))
                .andExpect(jsonPath("$.questions[0]").value("다시 만든 질문"))
                .andReturn().getResponse().getContentAsString();

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reread_guide WHERE member_id = ? AND work_id = ?",
                Long.class, reader.getId(), workId)).isEqualTo(1L);
        assertThat((String) JsonPath.read(second, "$.createdAt"))
                .isNotEqualTo(JsonPath.read(first, "$.createdAt"));
        getGuide(reader, workId).andExpect(jsonPath("$.howToRead").value("소리 내어 읽는다."));
    }

    @Test
    void AI에는_책_정보와_내_노트만_최근_것부터_보낸다() throws Exception {
        writeNote(reader, "{\"workId\":%d,\"page\":\"12\",\"quote\":\"구절 하나\",\"thought\":\"첫 노트\"}"
                .formatted(workId));
        writeNote(reader, "{\"workId\":%d,\"thought\":\"둘째 노트\"}".formatted(workId));
        writeNote(other, "{\"workId\":%d,\"thought\":\"남의 노트\"}".formatted(workId));
        given(guideClient.generate(any())).willReturn(FIRST);

        generate(reader, workId).andExpect(status().isOk());

        ArgumentCaptor<RereadGuidePrompt> captor = ArgumentCaptor.forClass(RereadGuidePrompt.class);
        verify(guideClient).generate(captor.capture());
        RereadGuidePrompt prompt = captor.getValue();
        assertThat(prompt.title()).isEqualTo("재독테스트책");
        assertThat(prompt.author()).isEqualTo("테스트저자");
        assertThat(prompt.description()).isEqualTo("책 소개");
        assertThat(prompt.notes()).extracting(RereadGuidePrompt.NoteInput::thought)
                .containsExactly("둘째 노트", "첫 노트");
        assertThat(prompt.notes().get(1).page()).isEqualTo("12");
        assertThat(prompt.notes().get(1).quote()).isEqualTo("구절 하나");
    }

    @Test
    void 노트가_없어도_만들_수_있다() throws Exception {
        given(guideClient.generate(any())).willReturn(FIRST);
        generate(reader, workId).andExpect(status().isOk());

        ArgumentCaptor<RereadGuidePrompt> captor = ArgumentCaptor.forClass(RereadGuidePrompt.class);
        verify(guideClient).generate(captor.capture());
        assertThat(captor.getValue().notes()).isEmpty();
    }

    @Test
    void 없는_작품이면_404이고_AI를_부르지_않는다() throws Exception {
        generate(reader, 999_999_999L).andExpect(status().isNotFound());
        getGuide(reader, 999_999_999L).andExpect(status().isNotFound());
        verify(guideClient, never()).generate(any());
    }

    // ---------- 실패·한도 ----------

    @Test
    void AI가_실패하면_502이고_저장된_가이드는_그대로다() throws Exception {
        given(guideClient.generate(any())).willReturn(FIRST)
                .willThrow(new BusinessException(ErrorCode.AI_API_ERROR));
        generate(reader, workId).andExpect(status().isOk());

        generate(reader, workId)
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("AI_API_ERROR"));
        getGuide(reader, workId).andExpect(jsonPath("$.perspectives[0].title").value("관계"));
    }

    @Test
    void AI_사용량_초과는_429로_알린다() throws Exception {
        given(guideClient.generate(any()))
                .willThrow(new BusinessException(ErrorCode.TOO_MANY_REQUESTS, "지금은 AI 사용량이 많습니다."));

        generate(reader, workId)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"))
                .andExpect(jsonPath("$.message").value("지금은 AI 사용량이 많습니다."));
        getGuide(reader, workId).andExpect(status().isNotFound());
    }

    @Test
    void 회원별_하루_한도를_넘으면_429이고_AI를_부르지_않는다() throws Exception {
        given(guideClient.generate(any())).willReturn(FIRST);
        for (int i = 0; i < 10; i++) {
            generate(reader, workId).andExpect(status().isOk());
        }

        generate(reader, workId)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"))
                .andExpect(jsonPath("$.message").value("재독 가이드는 하루에 10번까지 만들 수 있습니다. 내일 다시 시도해 주세요."));
        verify(guideClient, times(10)).generate(any());
        // 다른 회원은 따로 센다
        generate(other, workId).andExpect(status().isOk());
    }

    @Test
    void 로그인하지_않으면_401() throws Exception {
        mockMvc.perform(get("/api/works/{workId}/reread-guide", workId))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_REQUIRED"));
        mockMvc.perform(post("/api/works/{workId}/reread-guide", workId))
                .andExpect(status().isUnauthorized());
        verify(guideClient, never()).generate(any());
    }
}
