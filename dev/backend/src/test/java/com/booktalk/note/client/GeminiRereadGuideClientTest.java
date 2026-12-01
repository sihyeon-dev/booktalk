package com.booktalk.note.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Gemini 클라이언트: 응답 해석과 상태 코드별 오류. 실제 Gemini 대신 이 테스트가 띄운 작은 HTTP 서버를 부른다.
 */
class GeminiRereadGuideClientTest {

    static final ObjectMapper MAPPER = JsonMapper.builder().build();
    static final RereadGuidePrompt PROMPT = new RereadGuidePrompt("어린 왕자", "생텍쥐페리", null,
            List.of(new RereadGuidePrompt.NoteInput("12", null, "여우 장면")));
    static final String ANSWER = """
            {"perspectives":[{"title":" 관계 ","description":"여우를 본다."},{"title":"어른","description":"별들을 본다."},
            {"title":"셋","description":"셋째"},{"title":"넷","description":"넷째는 잘린다"}],
            "howToRead":"천천히 읽는다.","questions":["질문 하나","  "],"extra":"모르는 칸"}""";

    HttpServer server;

    @AfterEach
    void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    /** 응답 상태·본문을 정해 둔 서버를 띄우고, 받은 키 헤더와 경로를 기록한다. */
    private GeminiRereadGuideClient clientAnswering(int status, String body, AtomicReference<String> seen)
            throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            if (seen != null) {
                seen.set(exchange.getRequestURI().getPath() + " key=" + exchange.getRequestHeaders()
                        .getFirst("x-goog-api-key") + " query=" + exchange.getRequestURI().getQuery());
            }
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        return client("test-key", "http://127.0.0.1:" + server.getAddress().getPort());
    }

    private static GeminiRereadGuideClient client(String key, String baseUrl) {
        return new GeminiRereadGuideClient(new GeminiProperties(key, baseUrl, "gemini-test", 512,
                Duration.ofSeconds(2), Duration.ofSeconds(2)), MAPPER);
    }

    private static String success(String answer, String finishReason) {
        String escaped = MAPPER.writeValueAsString(answer);
        return """
                {"candidates":[{"content":{"parts":[{"text":"생각 중","thought":true},{"text":%s}],"role":"model"},
                "finishReason":"%s"}]}""".formatted(escaped, finishReason);
    }

    @Test
    void 키를_헤더로_보내고_답을_검사해_정리한다() throws IOException {
        AtomicReference<String> seen = new AtomicReference<>();
        RereadGuideContent content = clientAnswering(200, success(ANSWER, "STOP"), seen).generate(PROMPT);

        assertThat(seen.get()).isEqualTo("/v1beta/models/gemini-test:generateContent key=test-key query=null");
        assertThat(content.perspectives()).hasSize(3); // 넷째는 잘림
        assertThat(content.perspectives().getFirst().title()).isEqualTo("관계"); // 앞뒤 공백 제거
        assertThat(content.howToRead()).isEqualTo("천천히 읽는다.");
        assertThat(content.questions()).containsExactly("질문 하나"); // 빈 질문은 뺌
    }

    @Test
    void 키가_없으면_부르지_않고_502() {
        GeminiRereadGuideClient client = client(" ", "http://127.0.0.1:1");

        assertThatThrownBy(() -> client.generate(PROMPT))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo(ErrorCode.AI_API_ERROR);
                    assertThat(e.getMessage()).isEqualTo(GeminiRereadGuideClient.NOT_CONFIGURED_MESSAGE);
                });
    }

    @Test
    void Gemini가_429면_TOO_MANY_REQUESTS() throws IOException {
        GeminiRereadGuideClient client = clientAnswering(429, "{\"error\":{\"status\":\"RESOURCE_EXHAUSTED\"}}", null);

        assertThatThrownBy(() -> client.generate(PROMPT))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo(ErrorCode.TOO_MANY_REQUESTS);
                    assertThat(e.getMessage()).isEqualTo(GeminiRereadGuideClient.RATE_LIMITED_MESSAGE);
                });
    }

    @Test
    void Gemini가_400_403_500이면_AI_API_ERROR() throws IOException {
        for (int status : new int[] {400, 403, 500}) {
            GeminiRereadGuideClient client = clientAnswering(status, "{}", null);
            assertThatThrownBy(() -> client.generate(PROMPT))
                    .isInstanceOfSatisfying(BusinessException.class,
                            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.AI_API_ERROR));
            stop();
        }
    }

    @Test
    void 연결하지_못하면_AI_API_ERROR() {
        GeminiRereadGuideClient client = client("test-key", "http://127.0.0.1:1");

        assertThatThrownBy(() -> client.generate(PROMPT))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo(ErrorCode.AI_API_ERROR);
                    assertThat(e.getMessage()).isEqualTo(GeminiRereadGuideClient.TIMEOUT_MESSAGE);
                });
    }

    @Test
    void 차단되어_답이_없거나_잘리거나_모양이_틀리면_AI_API_ERROR() {
        List<String> bad = List.of(
                "{\"promptFeedback\":{\"blockReason\":\"SAFETY\"}}",
                success(ANSWER, "MAX_TOKENS"),
                success("JSON이 아님", "STOP"),
                success("{\"perspectives\":[],\"howToRead\":\"읽기\",\"questions\":[\"질문\"]}", "STOP"),
                success("{\"perspectives\":[{\"title\":\"t\",\"description\":\"d\"}],\"questions\":[\"질문\"]}", "STOP"));
        for (String body : bad) {
            GeminiResponse response = MAPPER.readValue(body, GeminiResponse.class);
            assertThatThrownBy(() -> GeminiRereadGuideClient.toContent(response, MAPPER))
                    .as(body)
                    .isInstanceOfSatisfying(BusinessException.class,
                            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.AI_API_ERROR));
        }
    }

    @Test
    void 노트는_태그로_감싸고_회원_정보는_넣지_않는다() {
        String text = GeminiRereadGuideClient.userText(PROMPT);

        assertThat(text).contains("책 제목: 어린 왕자", "저자: 생텍쥐페리", "책소개: (없음)",
                "<노트>\n쪽: 12\n생각: 여우 장면\n</노트>");
        assertThat(GeminiRereadGuideClient.userText(new RereadGuidePrompt("책", null, "소개", List.of())))
                .contains("독자의 독서 노트: (없음)")
                .doesNotContain("저자:");
    }
}
