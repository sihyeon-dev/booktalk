package com.booktalk.chat.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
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

/** 대화방 REST (api-spec.md 4.1): 목록·카드·개설·입장·나가기. 로컬 MySQL, 카카오는 목. */
@SpringBootTest
@AutoConfigureMockMvc
class ChatRoomControllerTest {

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

    @BeforeEach
    void setUp() {
        support = new ChatTestSupport(memberRepository, jdbc, bookSearchClient);
        isbn = support.registerBook(901, "대화방테스트책");
    }

    @AfterEach
    void cleanUp() {
        support.cleanUp();
    }

    private String token(Member member) {
        return "Bearer " + tokenProvider.createAccessToken(member.getId(), Role.USER);
    }

    private ResultActions createRoom(Member member, String body) throws Exception {
        return mockMvc.perform(post("/api/rooms").header("Authorization", token(member))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private Long createRoom(Member member, String title, int maxMembers) throws Exception {
        String body = """
                {"isbn13":"%s","title":"%s","tags":["재독"],"maxMembers":%d}
                """.formatted(isbn, title, maxMembers);
        String json = createRoom(member, body).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.roomId")).longValue();
    }

    private ResultActions join(Member member, Long roomId) throws Exception {
        return mockMvc.perform(post("/api/rooms/{id}/join", roomId).header("Authorization", token(member)));
    }

    private ResultActions leave(Member member, Long roomId) throws Exception {
        return mockMvc.perform(post("/api/rooms/{id}/leave", roomId).header("Authorization", token(member)));
    }

    private ResultActions card(Member member, Long roomId) throws Exception {
        return member == null
                ? mockMvc.perform(get("/api/rooms/{id}", roomId))
                : mockMvc.perform(get("/api/rooms/{id}", roomId).header("Authorization", token(member)));
    }

    // ---------- 개설 ----------

    @Test
    void 개설하면_201이고_만든_사람이_방장으로_참여한다() throws Exception {
        Member owner = support.member();
        String body = """
                {"isbn13":"%s","title":"  어린 왕자 다시 읽기  ","tags":["#재독","고전","재독"]}
                """.formatted(isbn);

        createRoom(owner, body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("어린 왕자 다시 읽기"))
                .andExpect(jsonPath("$.tags", contains("재독", "고전")))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.book.isbn13").value(isbn))
                .andExpect(jsonPath("$.book.title").value("대화방테스트책"))
                .andExpect(jsonPath("$.book.workId").isNumber())
                .andExpect(jsonPath("$.participantCount").value(1))
                .andExpect(jsonPath("$.maxMembers").value(30))
                .andExpect(jsonPath("$.messageCount").value(0))
                .andExpect(jsonPath("$.lastMessage").doesNotExist())
                .andExpect(jsonPath("$.joined").value(true))
                .andExpect(jsonPath("$.owner").value(true));
    }

    @Test
    void 비회원은_개설할_수_없다_401() throws Exception {
        mockMvc.perform(post("/api/rooms").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isbn13\":\"%s\",\"title\":\"방\"}".formatted(isbn)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_REQUIRED"));
    }

    @Test
    void 개설_입력_오류() throws Exception {
        Member owner = support.member();
        createRoom(owner, "{\"title\":\"방\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ISBN13_REQUIRED"));
        createRoom(owner, "{\"isbn13\":\"9791199999999\",\"title\":\"방\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("isbn13"));
        createRoom(owner, "{\"isbn13\":\"%s\",\"title\":\"  \"}".formatted(isbn))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("title"));
        createRoom(owner, "{\"isbn13\":\"%s\",\"title\":\"방\",\"tags\":[\"a\",\"b\",\"c\",\"d\"]}".formatted(isbn))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("tags"));
        createRoom(owner, "{\"isbn13\":\"%s\",\"title\":\"방\",\"tags\":[\"띄어 쓴 태그\"]}".formatted(isbn))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("tags[0]"));
        createRoom(owner, "{\"isbn13\":\"%s\",\"title\":\"방\",\"maxMembers\":1}".formatted(isbn))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("maxMembers"));
    }

    // ---------- 카드 ----------

    @Test
    void 카드는_비회원도_보고_joined_owner는_false() throws Exception {
        Member owner = support.member();
        Long roomId = createRoom(owner, "카드 확인", 30);

        card(null, roomId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roomId").value(roomId))
                .andExpect(jsonPath("$.joined").value(false))
                .andExpect(jsonPath("$.owner").value(false));
        card(null, Long.MAX_VALUE)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void 카드의_메시지_수와_최근_메시지는_일반_메시지만_센다() throws Exception {
        Member owner = support.member();
        Long roomId = createRoom(owner, "메시지 세기", 30);
        support.insertTalk(roomId, owner.getId(), "첫 메시지", 5);
        support.insertTalk(roomId, owner.getId(), "여우 장면이 좋았어요", 1);

        card(null, roomId)
                .andExpect(jsonPath("$.messageCount").value(2))
                .andExpect(jsonPath("$.lastMessage.content").value("여우 장면이 좋았어요"))
                .andExpect(jsonPath("$.lastMessage.nickname").value(owner.getNickname()));
    }

    // ---------- 입장 ----------

    @Test
    void 입장하면_참여자가_되고_다시_불러도_그대로_200() throws Exception {
        Member owner = support.member();
        Member reader = support.member();
        Long roomId = createRoom(owner, "입장 확인", 30);

        join(reader, roomId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.joined").value(true))
                .andExpect(jsonPath("$.owner").value(false))
                .andExpect(jsonPath("$.participantCount").value(2));
        join(reader, roomId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.participantCount").value(2));

        // 개설 1건 + 입장 1건. 이미 참여 중일 때 다시 부른 입장은 알림을 남기지 않는다.
        assertThat(support.countSystemMessages(roomId)).isEqualTo(2);
    }

    @Test
    void 정원이_찬_방은_409_ROOM_FULL() throws Exception {
        Member owner = support.member();
        Long roomId = createRoom(owner, "두 명 방", 2);
        join(support.member(), roomId).andExpect(status().isOk());

        join(support.member(), roomId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ROOM_FULL"));
    }

    @Test
    void 없는_방_입장은_404_비회원_입장은_401() throws Exception {
        join(support.member(), Long.MAX_VALUE)
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/rooms/{id}/join", 1L))
                .andExpect(status().isUnauthorized());
    }

    // ---------- 나가기 ----------

    @Test
    void 방장이_나가면_가장_먼저_들어온_사람이_방장이_되고_모두_나가면_종료된다() throws Exception {
        Member owner = support.member();
        Member first = support.member();
        Member second = support.member();
        Long roomId = createRoom(owner, "위임 확인", 30);
        join(first, roomId).andExpect(status().isOk());
        join(second, roomId).andExpect(status().isOk());

        leave(owner, roomId).andExpect(status().isNoContent());
        card(first, roomId)
                .andExpect(jsonPath("$.owner").value(true))
                .andExpect(jsonPath("$.participantCount").value(2));
        card(owner, roomId)
                .andExpect(jsonPath("$.joined").value(false));

        leave(second, roomId).andExpect(status().isNoContent());
        leave(first, roomId).andExpect(status().isNoContent());
        card(null, roomId)
                .andExpect(jsonPath("$.status").value("ENDED"))
                .andExpect(jsonPath("$.participantCount").value(0));

        // 종료된 방에 처음 들어오려 하면 409 ROOM_CLOSED
        join(support.member(), roomId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ROOM_CLOSED"));
        // 개설, 입장 2, 나감 3, 방장 위임 1, 종료 1
        assertThat(support.countSystemMessages(roomId)).isEqualTo(8);
    }

    @Test
    void 나갔다가_다시_들어오면_참여자로_돌아온다() throws Exception {
        Member owner = support.member();
        Member reader = support.member();
        Long roomId = createRoom(owner, "재입장", 30);
        join(reader, roomId).andExpect(status().isOk());
        leave(reader, roomId).andExpect(status().isNoContent());

        join(reader, roomId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.joined").value(true))
                .andExpect(jsonPath("$.participantCount").value(2));
    }

    @Test
    void 참여하지_않은_방에서_나가면_403_NOT_PARTICIPANT() throws Exception {
        Long roomId = createRoom(support.member(), "남의 방", 30);

        leave(support.member(), roomId)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_PARTICIPANT"));
        leave(support.member(), Long.MAX_VALUE)
                .andExpect(status().isNotFound());
    }

    // ---------- 목록 ----------

    @Test
    void 탐색_인기순은_최근_24시간_일반_메시지가_많은_방이_먼저() throws Exception {
        Member owner = support.member();
        String run = support.runId;
        Long quiet = createRoom(owner, run + " 조용한 방", 30);
        Long busy = createRoom(owner, run + " 바쁜 방", 30);
        Long old = createRoom(owner, run + " 어제 방", 30);
        support.insertTalk(quiet, owner.getId(), "하나", 10);
        support.insertTalk(busy, owner.getId(), "하나", 30);
        support.insertTalk(busy, owner.getId(), "둘", 20);
        support.insertTalk(old, owner.getId(), "오래됨", 60 * 25);
        support.insertTalk(old, owner.getId(), "오래됨", 60 * 26);
        support.insertTalk(old, owner.getId(), "오래됨", 60 * 27);

        mockMvc.perform(get("/api/rooms").param("keyword", run))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].roomId",
                        contains(busy.intValue(), quiet.intValue(), old.intValue())))
                .andExpect(jsonPath("$.hasNext").value(false));
        mockMvc.perform(get("/api/rooms").param("keyword", run).param("sort", "LATEST").param("size", "2"))
                .andExpect(jsonPath("$.items[*].roomId", contains(old.intValue(), busy.intValue())))
                .andExpect(jsonPath("$.hasNext").value(true));
        mockMvc.perform(get("/api/rooms").param("keyword", run).param("sort", "LATEST")
                        .param("page", "1").param("size", "2"))
                .andExpect(jsonPath("$.items[*].roomId", contains(quiet.intValue())))
                .andExpect(jsonPath("$.hasNext").value(false));
    }

    @Test
    void 검색은_방_제목_태그_책_제목에서_찾고_특수문자는_글자_그대로() throws Exception {
        Member owner = support.member();
        Long roomId = createRoom(owner, support.runId + " 검색", 30);

        mockMvc.perform(get("/api/rooms").param("keyword", "대화방테스트책"))
                .andExpect(jsonPath("$.items[*].roomId", hasItem(roomId.intValue())));
        mockMvc.perform(get("/api/rooms").param("keyword", support.runId))
                .andExpect(jsonPath("$.items", hasSize(1)));
        mockMvc.perform(get("/api/rooms").param("keyword", "%"))
                .andExpect(jsonPath("$.items[*].roomId", not(hasItem(roomId.intValue()))));
    }

    @Test
    void 내_대화방은_참여_중인_방만이고_종료된_방도_보인다() throws Exception {
        Member me = support.member();
        Member other = support.member();
        Long mine = createRoom(me, support.runId + " 내 방", 30);
        Long ended = createRoom(other, support.runId + " 끝난 방", 30);
        Long notMine = createRoom(other, support.runId + " 남의 방", 30);
        join(me, ended).andExpect(status().isOk());
        leave(other, ended).andExpect(status().isNoContent());   // 방장 위임 → 내가 방장
        jdbc.update("UPDATE chat_room SET status = 'ENDED' WHERE id = ?", ended);

        mockMvc.perform(get("/api/rooms").param("scope", "MINE").param("sort", "JOINED")
                        .header("Authorization", token(me)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].roomId", contains(ended.intValue(), mine.intValue())))
                .andExpect(jsonPath("$.items[0].status").value("ENDED"))
                .andExpect(jsonPath("$.items[*].roomId", not(hasItem(notMine.intValue()))));
        // 탐색에는 진행 중인 방만
        mockMvc.perform(get("/api/rooms").param("keyword", support.runId).param("sort", "LATEST")
                        .header("Authorization", token(me)))
                .andExpect(jsonPath("$.items[*].roomId", contains(notMine.intValue(), mine.intValue())))
                .andExpect(jsonPath("$.items[0].joined").value(false))
                .andExpect(jsonPath("$.items[1].joined").value(true))
                .andExpect(jsonPath("$.items[1].owner").value(true));
    }

    @Test
    void 목록_요청_오류() throws Exception {
        mockMvc.perform(get("/api/rooms").param("scope", "MINE"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_REQUIRED"));
        mockMvc.perform(get("/api/rooms").param("scope", "EXPLORE").param("sort", "JOINED"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        mockMvc.perform(get("/api/rooms").param("scope", "ALL"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("scope"));
        mockMvc.perform(get("/api/rooms").param("size", "51"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("size"));
    }
}
