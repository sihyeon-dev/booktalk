package com.booktalk.note.controller;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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

/** 독서 노트 (api-spec.md 6장): 내 노트 목록, 작성(빠른 메모 포함), 수정, 삭제. */
@SpringBootTest
@AutoConfigureMockMvc
class NoteControllerTest {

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
    Member other;
    Long roomId;
    Long workId;
    Long otherWorkId;

    @BeforeEach
    void setUp() throws Exception {
        support = new ChatTestSupport(memberRepository, jdbc, bookSearchClient);
        writer = member();
        other = member();
        roomId = openRoom(writer, support.registerBook(921, "노트테스트책"));
        workId = jdbc.queryForObject("SELECT work_id FROM chat_room WHERE id = ?", Long.class, roomId);
        Long otherRoomId = openRoom(other, support.registerBook(922, "다른노트책"));
        otherWorkId = jdbc.queryForObject("SELECT work_id FROM chat_room WHERE id = ?", Long.class, otherRoomId);
    }

    @AfterEach
    void cleanUp() {
        for (Member member : members) {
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
                        .content("{\"isbn13\":\"%s\",\"title\":\"노트 방\"}".formatted(isbn)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.roomId")).longValue();
    }

    private ResultActions create(Member member, String body) throws Exception {
        return mockMvc.perform(post("/api/notes").header("Authorization", token(member))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private Long createNote(Member member, Long work, String thought) throws Exception {
        String json = create(member, "{\"workId\":%d,\"thought\":\"%s\"}".formatted(work, thought))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.noteId")).longValue();
    }

    private ResultActions list(Member member, String... params) throws Exception {
        var request = get("/api/notes").header("Authorization", token(member));
        for (int i = 0; i < params.length; i += 2) {
            request.param(params[i], params[i + 1]);
        }
        return mockMvc.perform(request);
    }

    // ---------- 작성 ----------

    @Test
    void 노트를_쓰면_책_정보와_함께_돌려주고_빈_쪽수_구절은_null로_저장한다() throws Exception {
        create(writer, """
                {"workId":%d,"page":"  12~15 ","quote":"   ","thought":"여우 장면이 좋았다"}
                """.formatted(workId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.noteId").isNumber())
                .andExpect(jsonPath("$.book.workId").value(workId))
                .andExpect(jsonPath("$.book.title").value("노트테스트책"))
                .andExpect(jsonPath("$.page").value("12~15"))
                .andExpect(jsonPath("$.quote").doesNotExist())
                .andExpect(jsonPath("$.thought").value("여우 장면이 좋았다"))
                .andExpect(jsonPath("$.sourceRoom").doesNotExist())
                .andExpect(jsonPath("$.createdAt").isNotEmpty());
    }

    @Test
    void 서재에_없는_책에도_쓸_수_있고_없는_작품이면_404() throws Exception {
        // other가 만든 방의 작품: writer의 서재에도 대화방에도 없다
        createNote(writer, otherWorkId, "서재에 없어도 된다");

        create(writer, "{\"workId\":999999999,\"thought\":\"없는 책\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void 입력_규칙을_어기면_400과_칸_이름을_준다() throws Exception {
        create(writer, "{\"workId\":%d,\"thought\":\"  \"}".formatted(workId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value("thought"));

        create(writer, "{\"thought\":\"책 없음\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("workId"));

        create(writer, "{\"workId\":%d,\"page\":\"%s\",\"thought\":\"쪽수 김\"}".formatted(workId, "1".repeat(21)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("page"));

        create(writer, "{\"workId\":%d,\"quote\":\"%s\",\"thought\":\"구절 김\"}".formatted(workId, "가".repeat(1001)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("quote"));

        create(writer, "{\"workId\":%d,\"thought\":\"%s\"}".formatted(workId, "가".repeat(10001)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("thought"));
    }

    @Test
    void 비회원은_401() throws Exception {
        mockMvc.perform(get("/api/notes"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_REQUIRED"));
    }

    // ---------- 빠른 메모 ----------

    @Test
    void 참여_중인_방의_빠른_메모는_출처_방과_함께_저장한다() throws Exception {
        create(writer, "{\"workId\":%d,\"thought\":\"대화 중 메모\",\"sourceRoomId\":%d}".formatted(workId, roomId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sourceRoom.roomId").value(roomId))
                .andExpect(jsonPath("$.sourceRoom.title").value("노트 방"));
    }

    @Test
    void 참여하지_않은_방이면_403_방의_책과_다르면_400_없는_방이면_404() throws Exception {
        create(other, "{\"workId\":%d,\"thought\":\"남의 방\",\"sourceRoomId\":%d}".formatted(workId, roomId))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_PARTICIPANT"));

        create(writer, "{\"workId\":%d,\"thought\":\"책 다름\",\"sourceRoomId\":%d}".formatted(otherWorkId, roomId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        create(writer, "{\"workId\":%d,\"thought\":\"없는 방\",\"sourceRoomId\":999999999}".formatted(workId))
                .andExpect(status().isNotFound());

        // 나간 방도 참여 중이 아니다
        mockMvc.perform(post("/api/rooms/{id}/join", roomId).header("Authorization", token(other)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/rooms/{id}/leave", roomId).header("Authorization", token(other)))
                .andExpect(status().isNoContent());
        create(other, "{\"workId\":%d,\"thought\":\"나간 방\",\"sourceRoomId\":%d}".formatted(workId, roomId))
                .andExpect(status().isForbidden());
    }

    // ---------- 목록 ----------

    @Test
    void 목록은_내_노트만_최신순으로_주고_workId로_책별로_거른다() throws Exception {
        createNote(writer, workId, "첫째");
        createNote(writer, otherWorkId, "둘째");
        createNote(writer, workId, "셋째");
        createNote(other, workId, "남의 노트");

        list(writer)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].thought", contains("셋째", "둘째", "첫째")))
                .andExpect(jsonPath("$.hasNext").value(false));

        list(writer, "workId", String.valueOf(workId))
                .andExpect(jsonPath("$.items[*].thought", contains("셋째", "첫째")));

        list(writer, "size", "2")
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.hasNext").value(true));

        // 노트가 없는 책은 빈 목록
        list(other, "workId", String.valueOf(otherWorkId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)));
    }

    @Test
    void 목록_요청값이_범위를_벗어나면_400() throws Exception {
        list(writer, "size", "51").andExpect(status().isBadRequest());
        list(writer, "page", "-1").andExpect(status().isBadRequest());
        list(writer, "workId", "0").andExpect(status().isBadRequest());
    }

    // ---------- 수정·삭제 ----------

    @Test
    void 본인은_수정하고_삭제할_수_있다() throws Exception {
        Long noteId = createNote(writer, workId, "처음 생각");

        mockMvc.perform(patch("/api/notes/{id}", noteId).header("Authorization", token(writer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"page\":\"30\",\"quote\":\"새 구절\",\"thought\":\"바뀐 생각\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.noteId").value(noteId))
                .andExpect(jsonPath("$.page").value("30"))
                .andExpect(jsonPath("$.quote").value("새 구절"))
                .andExpect(jsonPath("$.thought").value("바뀐 생각"))
                .andExpect(jsonPath("$.book.workId").value(workId));

        mockMvc.perform(delete("/api/notes/{id}", noteId).header("Authorization", token(writer)))
                .andExpect(status().isNoContent());
        list(writer).andExpect(jsonPath("$.items", hasSize(0)));
    }

    @Test
    void 남의_노트를_고치거나_지우려_하면_404() throws Exception {
        Long noteId = createNote(writer, workId, "내 노트");

        mockMvc.perform(patch("/api/notes/{id}", noteId).header("Authorization", token(other))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"thought\":\"가로채기\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mockMvc.perform(delete("/api/notes/{id}", noteId).header("Authorization", token(other)))
                .andExpect(status().isNotFound());

        list(writer).andExpect(jsonPath("$.items[0].thought").value("내 노트"));
    }
}
