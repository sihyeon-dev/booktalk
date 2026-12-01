package com.booktalk.chat.websocket;

import static org.assertj.core.api.Assertions.assertThat;

import com.booktalk.auth.jwt.JwtTokenProvider;
import com.booktalk.book.client.BookSearchClient;
import com.booktalk.chat.ChatTestSupport;
import com.booktalk.chat.dto.RoomCreateRequest;
import com.booktalk.chat.service.ChatRoomService;
import com.booktalk.member.entity.Member;
import com.booktalk.member.entity.Role;
import com.booktalk.member.repository.MemberRepository;
import com.jayway.jsonpath.JsonPath;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.Message;
import org.springframework.messaging.converter.SimpleMessageConverter;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.broker.SimpleBrokerMessageHandler;
import org.springframework.messaging.simp.user.SimpUser;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.util.MimeTypeUtils;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

/**
 * 실시간 채팅 (api-spec.md 4.2)을 실제 서버 포트에 STOMP로 연결해 확인한다.
 * 커밋 뒤 발행을 확인해야 하므로 테스트 트랜잭션(롤백)을 쓰지 않고, 만든 행은 끝날 때 지운다.
 * 프레임 본문은 바이트로 주고받고 JSON은 JsonPath로 읽는다(서버의 JSON 변환을 그대로 보기 위해).
 * 구독이 브로커에 등록됐는지는 내장 브로커의 구독 목록을 직접 확인한다(awaitSubscribers).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ChatStompTest {

    private static final long WAIT_SECONDS = 5;

    @LocalServerPort
    int port;

    @Autowired
    JwtTokenProvider tokenProvider;

    @Autowired
    MemberRepository memberRepository;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ChatRoomService chatRoomService;

    @Autowired
    SimpleBrokerMessageHandler brokerHandler;

    @Autowired
    SimpUserRegistry userRegistry;

    @MockitoBean
    BookSearchClient bookSearchClient;

    ChatTestSupport support;
    WebSocketStompClient stompClient;
    final List<StompSession> sessions = new ArrayList<>();

    Member owner;
    Member reader;
    Long roomId;

    @BeforeEach
    void setUp() {
        support = new ChatTestSupport(memberRepository, jdbc, bookSearchClient);
        stompClient = new WebSocketStompClient(new StandardWebSocketClient());
        stompClient.setMessageConverter(new SimpleMessageConverter());
        String isbn = support.registerBook(904, "실시간테스트책");
        owner = support.member();
        reader = support.member();
        roomId = chatRoomService.create(new RoomCreateRequest(isbn, "실시간", List.of(), 30), owner.getId()).roomId();
        chatRoomService.join(roomId, reader.getId());
    }

    @AfterEach
    void cleanUp() {
        // ERROR 프레임 뒤 서버가 연결을 닫는 중이면 isConnected가 true여도 disconnect가 실패할 수 있다. 정리라서 무시한다.
        for (StompSession session : sessions) {
            try {
                if (session.isConnected()) {
                    session.disconnect();
                }
            } catch (RuntimeException ignored) {
                // 이미 닫힌 연결
            }
        }
        stompClient.stop();
        support.cleanUp();
    }

    // ---------- 도우미 ----------

    /** ERROR 프레임의 message 헤더와 연결 끊김을 모은다. */
    static class Events extends StompSessionHandlerAdapter {
        final BlockingQueue<String> errors = new LinkedBlockingQueue<>();

        @Override
        public Type getPayloadType(StompHeaders headers) {
            return byte[].class;
        }

        @Override
        public void handleFrame(StompHeaders headers, Object payload) {
            errors.add("ERROR:" + headers.getFirst("message"));
        }

        @Override
        public void handleException(StompSession session, org.springframework.messaging.simp.stomp.StompCommand command,
                                    StompHeaders headers, byte[] payload, Throwable exception) {
            errors.add("EXCEPTION:" + command + ":" + exception);
        }

        @Override
        public void handleTransportError(StompSession session, Throwable exception) {
            errors.add("TRANSPORT:" + exception.getClass().getSimpleName());
        }
    }

    record Connection(StompSession session, Events events) {
    }

    private Connection connect(String authorization) throws Exception {
        StompHeaders headers = new StompHeaders();
        if (authorization != null) {
            headers.add("Authorization", authorization);
        }
        Events events = new Events();
        StompSession session = stompClient.connectAsync("ws://localhost:" + port + "/ws",
                new WebSocketHttpHeaders(), headers, events).get(WAIT_SECONDS, TimeUnit.SECONDS);
        sessions.add(session);
        return new Connection(session, events);
    }

    private Connection connect(Member member) throws Exception {
        return connect("Bearer " + tokenProvider.createAccessToken(member.getId(), Role.USER));
    }

    /** 받은 프레임 본문(JSON 문자열)을 모은다. */
    private static BlockingQueue<String> subscribe(StompSession session, String destination) {
        BlockingQueue<String> received = new LinkedBlockingQueue<>();
        session.subscribe(destination, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return byte[].class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                received.add(new String((byte[]) payload, StandardCharsets.UTF_8));
            }
        });
        return received;
    }

    private static void send(StompSession session, String destination, String json) {
        StompHeaders headers = new StompHeaders();
        headers.setDestination(destination);
        headers.setContentType(MimeTypeUtils.APPLICATION_JSON);
        session.send(headers, json.getBytes(StandardCharsets.UTF_8));
    }

    private void sendTalk(StompSession session, String content) {
        send(session, "/app/rooms/" + roomId + "/messages", "{\"content\":\"" + content + "\"}");
    }

    private static String next(BlockingQueue<String> queue) throws InterruptedException {
        String value = queue.poll(WAIT_SECONDS, TimeUnit.SECONDS);
        assertThat(value).as("%d초 안에 프레임이 와야 한다", WAIT_SECONDS).isNotNull();
        return value;
    }

    /**
     * 연결이 거부될 때 받은 ERROR 프레임(ERROR:코드)을 돌려준다. 서버는 ERROR를 보낸 뒤 바로 연결을 끊는데,
     * 느린 환경(CI)에서는 클라이언트가 연결 끊김(TRANSPORT:...)을 ERROR보다 먼저 알릴 수 있어 끊김은 건너뛴다.
     */
    private static String nextError(BlockingQueue<String> queue) throws InterruptedException {
        List<String> skipped = new ArrayList<>();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS);
        while (true) {
            long left = deadline - System.nanoTime();
            String value = left > 0 ? queue.poll(left, TimeUnit.NANOSECONDS) : null;
            assertThat(value).as("%d초 안에 ERROR 프레임이 와야 한다 (건너뛴 이벤트: %s)", WAIT_SECONDS, skipped).isNotNull();
            if (!value.startsWith("TRANSPORT:")) {
                return value;
            }
            skipped.add(value);
        }
    }

    /**
     * 이 방 주소의 구독이 브로커에 count개 등록될 때까지 기다린다. 구독은 스레드 풀에서 처리되므로
     * 클라이언트가 SUBSCRIBE를 보낸 직후에는 아직 등록 전일 수 있다.
     */
    private void awaitSubscribers(int count) throws InterruptedException {
        awaitBroker("/topic/rooms/" + roomId, count);
    }

    /**
     * member의 /user/queue/errors 구독이 브로커에 등록될 때까지. 사용자 주소는 서버가 세션별 주소
     * /queue/errors-user{서버 세션 id}로 바꿔 등록하므로, 사용자 레지스트리에서 세션 id를 얻어 그 주소를 확인한다.
     */
    private void awaitErrorQueue(Member member) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS);
        SimpUser user;
        while ((user = userRegistry.getUser(String.valueOf(member.getId()))) == null || user.getSessions().isEmpty()) {
            assertThat(System.nanoTime()).as("연결이 등록돼야 한다").isLessThan(deadline);
            Thread.sleep(20);
        }
        String sessionId = user.getSessions().iterator().next().getId();
        awaitBroker("/queue/errors-user" + sessionId, 1);
    }

    private void awaitBroker(String destination, int count) throws InterruptedException {
        SimpMessageHeaderAccessor accessor = SimpMessageHeaderAccessor.create(SimpMessageType.MESSAGE);
        accessor.setDestination(destination);
        Message<byte[]> probe = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS);
        while (brokerHandler.getSubscriptionRegistry().findSubscriptions(probe).size() < count) {
            assertThat(System.nanoTime()).as("%s 구독 %d개가 등록돼야 한다", destination, count).isLessThan(deadline);
            Thread.sleep(20);
        }
    }

    // ---------- 테스트 ----------

    @Test
    void 한_사람이_보낸_메시지를_같은_방의_다른_사람이_받는다() throws Exception {
        Connection a = connect(owner);
        Connection b = connect(reader);
        BlockingQueue<String> toA = subscribe(a.session(), "/topic/rooms/" + roomId);
        BlockingQueue<String> toB = subscribe(b.session(), "/topic/rooms/" + roomId);
        awaitSubscribers(2);

        sendTalk(a.session(), "여우 장면이 좋았어요");

        String message = next(toB);
        assertThat(JsonPath.<String>read(message, "$.type")).isEqualTo("TALK");
        assertThat(JsonPath.<String>read(message, "$.content")).isEqualTo("여우 장면이 좋았어요");
        assertThat(JsonPath.<String>read(message, "$.sender.nickname")).isEqualTo(owner.getNickname());
        assertThat(JsonPath.<Object>read(message, "$.event")).isNull();
        // 시각은 ISO 문자열(api-spec.md 1.1). 스프링 부트의 JSON 설정으로 보내는지 확인
        assertThat(JsonPath.<String>read(message, "$.createdAt")).matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}.*");

        // 저장과 방의 최근 메시지 시각 갱신
        Long saved = jdbc.queryForObject(
                "SELECT COUNT(*) FROM chat_message WHERE room_id = ? AND type = 'TALK'", Long.class, roomId);
        assertThat(saved).isEqualTo(1);
        // 실시간으로 받은 시각과 REST로 다시 읽은 시각이 같다(DB 정밀도로 잘라 기록, JpaConfig)
        var restMessage = chatRoomService.getMessages(roomId, null, 1, owner.getId()).items().getFirst();
        assertThat(JsonPath.<String>read(message, "$.createdAt"))
                .startsWith(restMessage.createdAt().toString().replaceAll("0+$", ""));
        assertThat(JsonPath.<Number>read(message, "$.messageId").longValue()).isEqualTo(restMessage.messageId());
        // 보낸 사람도 같은 구독으로 자기 메시지를 받는다(프론트는 이것으로 화면에 그림)
        assertThat(JsonPath.<String>read(next(toA), "$.content")).isEqualTo("여우 장면이 좋았어요");
        assertThat(jdbc.queryForObject("SELECT last_message_at FROM chat_room WHERE id = ?", Object.class, roomId))
                .isNotNull();
    }

    @Test
    void REST로_입장하면_방_구독자에게_JOIN_시스템_메시지가_간다() throws Exception {
        Connection a = connect(owner);
        BlockingQueue<String> toA = subscribe(a.session(), "/topic/rooms/" + roomId);
        awaitSubscribers(1);

        Member newcomer = support.member();
        chatRoomService.join(roomId, newcomer.getId());

        String message = next(toA);
        assertThat(JsonPath.<String>read(message, "$.type")).isEqualTo("SYSTEM");
        assertThat(JsonPath.<Object>read(message, "$.sender")).isNull();
        assertThat(JsonPath.<String>read(message, "$.event")).isEqualTo("JOIN");
        assertThat(JsonPath.<String>read(message, "$.content")).contains(newcomer.getNickname());
    }

    @Test
    void 종료된_방에_보내면_보낸_사람에게만_ROOM_CLOSED() throws Exception {
        Connection b = connect(reader);
        BlockingQueue<String> errorsToB = subscribe(b.session(), "/user/queue/errors");
        awaitErrorQueue(reader);
        chatRoomService.end(roomId, owner.getId());

        sendTalk(b.session(), "아직 있나요");

        String error = next(errorsToB);
        assertThat(JsonPath.<String>read(error, "$.code")).isEqualTo("ROOM_CLOSED");
        assertThat(JsonPath.<Integer>read(error, "$.status")).isEqualTo(409);
    }

    @Test
    void 빈_메시지나_JSON이_아닌_본문은_INVALID_INPUT() throws Exception {
        Connection b = connect(reader);
        BlockingQueue<String> errorsToB = subscribe(b.session(), "/user/queue/errors");
        awaitErrorQueue(reader);

        sendTalk(b.session(), "   ");
        assertThat(JsonPath.<String>read(next(errorsToB), "$.code")).isEqualTo("INVALID_INPUT");

        send(b.session(), "/app/rooms/" + roomId + "/messages", "JSON 아님");
        assertThat(JsonPath.<String>read(next(errorsToB), "$.code")).isEqualTo("INVALID_INPUT");
    }

    @Test
    void 참여하지_않은_방을_구독하면_연결이_거부된다() throws Exception {
        Connection stranger = connect(support.member());
        subscribe(stranger.session(), "/topic/rooms/" + roomId);

        assertThat(nextError(stranger.events().errors)).isEqualTo("ERROR:NOT_PARTICIPANT");
    }

    @Test
    void 허용되지_않은_주소의_구독과_topic으로_직접_보내기는_거부된다() throws Exception {
        Connection b = connect(reader);
        subscribe(b.session(), "/queue/errors-user" + b.session().getSessionId());
        assertThat(nextError(b.events().errors)).isEqualTo("ERROR:FORBIDDEN");

        Connection a = connect(owner);
        send(a.session(), "/topic/rooms/" + roomId, "{\"content\":\"서버를 거치지 않은 메시지\"}");
        assertThat(nextError(a.events().errors)).isEqualTo("ERROR:FORBIDDEN");
    }

    @Test
    void 토큰이_없거나_틀리면_연결이_거부된다() {
        for (String authorization : new String[] {null, "Bearer broken"}) {
            Events events = new Events();
            StompHeaders headers = new StompHeaders();
            if (authorization != null) {
                headers.add("Authorization", authorization);
            }
            var future = stompClient.connectAsync("ws://localhost:" + port + "/ws",
                    new WebSocketHttpHeaders(), headers, events);
            boolean connected;
            try {
                connected = future.get(WAIT_SECONDS, TimeUnit.SECONDS).isConnected();
            } catch (Exception e) {
                connected = false;
            }
            String first = events.errors.peek();
            assertThat(connected && first == null)
                    .as("토큰 %s: 연결되면 안 된다 (받은 것: %s)", authorization, first)
                    .isFalse();
        }
    }
}
