package com.booktalk.library.controller;

import static com.booktalk.book.BookFixtures.book;
import static com.booktalk.book.BookFixtures.testIsbn;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.booktalk.auth.jwt.JwtTokenProvider;
import com.booktalk.book.client.BookInfo;
import com.booktalk.book.client.BookSearchClient;
import com.booktalk.book.repository.EditionRepository;
import com.booktalk.book.repository.WorkRepository;
import com.booktalk.library.repository.BookshelfRepository;
import com.booktalk.library.repository.ShelfBookRepository;
import com.booktalk.library.repository.ShelfItemRepository;
import com.booktalk.library.service.LibraryService;
import com.booktalk.member.entity.Member;
import com.booktalk.member.entity.Role;
import com.booktalk.member.repository.MemberRepository;
import com.jayway.jsonpath.JsonPath;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 서재 표지 업로드 (api-spec.md 5.1, prd.md 4.4): 성공·다시 올리기·카카오/기본 표지로 되돌리기·빼기의 파일 정리,
 * 크기 초과·형식 오류·위장 파일, 남의 책, /files/** 제공. 업로드 폴더는 임시 폴더로 바꿔 실제 uploads/를 건드리지 않는다.
 * 테스트 ISBN은 700번대를 쓴다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ShelfCoverUploadControllerTest {

    private static final Path UPLOAD_DIR = createTempDir();

    /** 형식별 파일 머리(매직 바이트) + 채움 바이트 */
    private static final byte[] PNG = withTail(new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A});
    private static final byte[] JPEG = withTail(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0});
    private static final byte[] WEBP = withTail(new byte[]{'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P'});
    private static final byte[] GIF = withTail("GIF89a".getBytes(StandardCharsets.US_ASCII));

    @DynamicPropertySource
    static void uploadDir(DynamicPropertyRegistry registry) {
        registry.add("booktalk.upload.dir", UPLOAD_DIR::toString);
    }

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtTokenProvider tokenProvider;

    @Autowired
    LibraryService libraryService;

    @Autowired
    MemberRepository memberRepository;

    @Autowired
    BookshelfRepository bookshelfRepository;

    @Autowired
    ShelfBookRepository shelfBookRepository;

    @Autowired
    ShelfItemRepository shelfItemRepository;

    @Autowired
    EditionRepository editionRepository;

    @Autowired
    WorkRepository workRepository;

    @Autowired
    TransactionTemplate transactionTemplate;

    @MockitoBean
    BookSearchClient bookSearchClient;

    private final Map<String, BookInfo> books = new HashMap<>();
    private final List<Long> memberIds = new ArrayList<>();
    private Long memberId;
    private String token;

    @BeforeEach
    void setUp() {
        given(bookSearchClient.findByIsbn13(anyString()))
                .willAnswer(inv -> Optional.ofNullable(books.get(inv.<String>getArgument(0))));
        memberId = newMember().getId();
        token = bearer(memberId);
    }

    @AfterEach
    void cleanUp() throws IOException {
        transactionTemplate.executeWithoutResult(status -> {
            for (Long id : memberIds) {
                bookshelfRepository.findByMemberId(id).ifPresent(shelf -> {
                    shelfItemRepository.deleteAll(shelfItemRepository.findWithItemByShelfId(shelf.getId()));
                    shelfBookRepository.deleteAll(shelfBookRepository.findShelf(shelf.getId()));
                    shelfBookRepository.flush();
                    bookshelfRepository.delete(shelf);
                    bookshelfRepository.flush();
                });
                memberRepository.deleteById(id);
            }
        });
        List<Long> workIds = new ArrayList<>();
        for (String isbn : books.keySet()) {
            editionRepository.findWithWorkByIsbn13(isbn).ifPresent(edition -> {
                workIds.add(edition.getWork().getId());
                editionRepository.delete(edition);
            });
        }
        workIds.stream().distinct().forEach(workRepository::deleteById);
        clearDir(UPLOAD_DIR);
    }

    @AfterAll
    static void removeUploadDir() throws IOException {
        clearDir(UPLOAD_DIR);
        Files.deleteIfExists(UPLOAD_DIR);
    }

    @Test
    void 토큰_없이_올리면_401() throws Exception {
        mockMvc.perform(multipart("/api/shelves/me/books/1/cover").file(file("a.png", "image/png", PNG)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_REQUIRED"));
    }

    @Test
    void png를_올리면_UPLOAD_표지가_되고_files_주소로_누구나_받을_수_있다() throws Exception {
        long book = add(701, "업로드 첫 표지");
        String coverUrl = upload(book, file("내 표지.PNG", "image/png", PNG))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shelfBookId").value(book))
                .andExpect(jsonPath("$.coverSource").value("UPLOAD"))
                .andExpect(jsonPath("$.book.title").value("업로드 첫 표지"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String url = JsonPath.read(coverUrl, "$.coverUrl");
        // 이름은 서버가 정한다: 사용자 파일 이름(내 표지.PNG)은 쓰지 않고 확인한 형식의 확장자를 붙인다
        assertThat(url).matches("/files/covers/[0-9a-f-]{36}\\.png");
        assertThat(storedFiles()).containsExactly(url.substring("/files/".length()));

        mockMvc.perform(get(url))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"))
                .andExpect(content().bytes(PNG));
        mockMvc.perform(get("/api/shelves/me/books").header("Authorization", token))
                .andExpect(jsonPath("$[0].coverSource").value("UPLOAD"))
                .andExpect(jsonPath("$[0].coverUrl").value(url));
    }

    @Test
    void 다른_사람_서재에서도_올린_표지가_보인다() throws Exception {
        long book = add(702, "업로드 공개 서재");
        String url = uploadedUrl(book, file("c.webp", "image/webp", WEBP));
        assertThat(url).endsWith(".webp");
        Long shelfId = bookshelfRepository.findByMemberId(memberId).orElseThrow().getId();
        mockMvc.perform(patch("/api/shelves/me").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"isPublic\":true}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/shelves/" + shelfId + "/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].coverSource").value("UPLOAD"))
                .andExpect(jsonPath("$[0].coverUrl").value(url));
    }

    @Test
    void 다시_올리면_이전_파일을_지운다() throws Exception {
        long book = add(703, "업로드 다시");
        String first = uploadedUrl(book, file("a.png", "image/png", PNG));
        String second = uploadedUrl(book, file("b.jpeg", "image/jpeg", JPEG));
        assertThat(second).endsWith(".jpg").isNotEqualTo(first);
        assertThat(storedFiles()).containsExactly(second.substring("/files/".length()));
        mockMvc.perform(get(first)).andExpect(status().isNotFound());
    }

    @Test
    void 카카오_표지나_기본_표지로_바꾸면_올린_파일을_지운다() throws Exception {
        long book = add(704, "업로드 되돌리기");
        uploadedUrl(book, file("a.png", "image/png", PNG));
        changeCover(book, "KAKAO")
                .andExpect(jsonPath("$.coverSource").value("KAKAO"))
                .andExpect(jsonPath("$.coverUrl").value("https://example.com/cover.jpg"));
        assertThat(storedFiles()).isEmpty();

        uploadedUrl(book, file("a.png", "image/png", PNG));
        changeCover(book, "NONE")
                .andExpect(jsonPath("$.coverSource").value("NONE"))
                .andExpect(jsonPath("$.coverUrl").value((Object) null));
        assertThat(storedFiles()).isEmpty();
    }

    @Test
    void 표지를_바꾸지_않는_변경은_올린_파일을_그대로_둔다() throws Exception {
        long book = add(705, "업로드 한줄평");
        String url = uploadedUrl(book, file("a.png", "image/png", PNG));
        mockMvc.perform(patch("/api/shelves/me/books/" + book).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"oneLineReview\":\"좋다\",\"readStatus\":\"DONE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coverSource").value("UPLOAD"))
                .andExpect(jsonPath("$.coverUrl").value(url));
        assertThat(storedFiles()).hasSize(1);
    }

    @Test
    void 서재에서_빼면_올린_파일을_지운다() throws Exception {
        long book = add(706, "업로드 빼기");
        uploadedUrl(book, file("a.png", "image/png", PNG));
        mockMvc.perform(delete("/api/shelves/me/books/" + book).header("Authorization", token))
                .andExpect(status().isNoContent());
        assertThat(storedFiles()).isEmpty();
    }

    @Test
    void 크기를_넘으면_400_FILE_TOO_LARGE() throws Exception {
        long book = add(707, "업로드 크기");
        byte[] big = Arrays.copyOf(PNG, 2 * 1024 * 1024 + 1);
        upload(book, file("big.png", "image/png", big))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("FILE_TOO_LARGE"))
                .andExpect(jsonPath("$.message").value("표지 이미지는 2MB 이하만 올릴 수 있습니다."));
        // 딱 2MB는 받는다
        upload(book, file("max.png", "image/png", Arrays.copyOf(PNG, 2 * 1024 * 1024)))
                .andExpect(status().isOk());
        assertThat(storedFiles()).hasSize(1);
    }

    @Test
    void 받지_않는_형식이나_위장_파일은_400_INVALID_FILE_TYPE() throws Exception {
        long book = add(708, "업로드 형식");
        List<MockMultipartFile> rejected = List.of(
                file("a.gif", "image/gif", GIF),                            // 받지 않는 형식
                file("a.png", "image/png", GIF),                            // 이름·타입만 png인 gif(위장)
                file("a.png", "image/png", "<script>".getBytes()),          // 이미지가 아닌 내용
                file("a.jpg", "image/jpeg", PNG),                           // 내용은 png인데 jpg라고 보냄
                file("a.png", "image/jpeg", PNG),                           // 확장자와 Content-Type이 다름
                file("a.png", "text/plain", PNG),                           // 이미지 Content-Type이 아님
                file("png", "image/png", PNG),                              // 확장자 없음
                file("a.png.exe", "image/png", PNG));                       // 마지막 확장자가 다름
        for (MockMultipartFile f : rejected) {
            upload(book, f)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_FILE_TYPE"));
        }
        mockMvc.perform(get("/api/shelves/me/books").header("Authorization", token))
                .andExpect(jsonPath("$[0].coverSource").value("KAKAO"));
        assertThat(storedFiles()).isEmpty();
    }

    @Test
    void 파일_이름에_경로를_넣어도_서버가_정한_이름으로_업로드_폴더_안에만_저장한다() throws Exception {
        long book = add(709, "업로드 경로");
        String url = uploadedUrl(book, file("../../../evil.png", "image/png", PNG));
        assertThat(url).matches("/files/covers/[0-9a-f-]{36}\\.png");
        assertThat(storedFiles()).containsExactly(url.substring("/files/".length()));
        // 저장 폴더 밖을 가리키는 주소는 내려주지 않는다(보안 방화벽이 400으로 먼저 거절)
        mockMvc.perform(get("/files/../build.gradle")).andExpect(status().is4xxClientError());
    }

    @Test
    void 파일이_없거나_비었거나_multipart가_아니면_400_INVALID_INPUT() throws Exception {
        long book = add(710, "업로드 빈 파일");
        mockMvc.perform(multipart("/api/shelves/me/books/" + book + "/cover").header("Authorization", token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        upload(book, file("a.png", "image/png", new byte[0]))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        mockMvc.perform(post("/api/shelves/me/books/" + book + "/cover").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    void 남의_책은_403_없는_책은_404이고_파일을_남기지_않는다() throws Exception {
        long book = add(711, "업로드 남의 책");
        String other = bearer(newMember().getId());
        mockMvc.perform(multipart("/api/shelves/me/books/" + book + "/cover")
                        .file(file("a.png", "image/png", PNG)).header("Authorization", other))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        upload(Long.MAX_VALUE, file("a.png", "image/png", PNG))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        assertThat(storedFiles()).isEmpty();
        mockMvc.perform(get("/api/shelves/me/books").header("Authorization", token))
                .andExpect(jsonPath("$[0].coverSource").value("KAKAO"));
    }

    @Test
    void 담을_때_UPLOAD는_여전히_400() throws Exception {
        String isbn = register(712, "업로드 담기");
        mockMvc.perform(post("/api/shelves/me/books").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isbn13\":\"" + isbn + "\",\"coverSource\":\"UPLOAD\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    // ---------- 도우미 ----------

    private ResultActions upload(long shelfBookId, MockMultipartFile f) throws Exception {
        return mockMvc.perform(multipart("/api/shelves/me/books/" + shelfBookId + "/cover")
                .file(f).header("Authorization", token));
    }

    private String uploadedUrl(long shelfBookId, MockMultipartFile f) throws Exception {
        String response = upload(shelfBookId, f).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JsonPath.read(response, "$.coverUrl");
    }

    private ResultActions changeCover(long shelfBookId, String source) throws Exception {
        return mockMvc.perform(patch("/api/shelves/me/books/" + shelfBookId).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"coverSource\":\"" + source + "\"}"))
                .andExpect(status().isOk());
    }

    private static MockMultipartFile file(String name, String contentType, byte[] content) {
        return new MockMultipartFile("file", name, contentType, content);
    }

    /** 업로드 폴더 안의 파일(폴더 기준 상대 경로, / 구분) */
    private static List<String> storedFiles() throws IOException {
        if (!Files.exists(UPLOAD_DIR)) {
            return List.of();
        }
        try (Stream<Path> paths = Files.walk(UPLOAD_DIR)) {
            return paths.filter(Files::isRegularFile)
                    .map(p -> UPLOAD_DIR.relativize(p).toString().replace('\\', '/'))
                    .toList();
        }
    }

    private static void clearDir(Path dir) throws IOException {
        if (!Files.exists(dir)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(dir)) {
            for (Path p : paths.sorted(Comparator.reverseOrder()).toList()) {
                if (!p.equals(dir)) {
                    Files.delete(p);
                }
            }
        }
    }

    private static Path createTempDir() {
        try {
            return Files.createTempDirectory("booktalk-cover-test");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static byte[] withTail(byte[] head) {
        byte[] bytes = Arrays.copyOf(head, head.length + 64);
        Arrays.fill(bytes, head.length, bytes.length, (byte) 7);
        return bytes;
    }

    private Member newMember() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        Member member = transactionTemplate.execute(status -> {
            Member saved = memberRepository.save(
                    Member.join("cover-" + suffix + "@test.booktalk", "hash", "cover-" + suffix));
            libraryService.createShelf(saved);
            return saved;
        });
        memberIds.add(member.getId());
        return member;
    }

    private String bearer(Long id) {
        return "Bearer " + tokenProvider.createAccessToken(id, Role.USER);
    }

    private String register(int number, String title) {
        String isbn = testIsbn(number);
        books.put(isbn, book(isbn, title, "업로드 저자"));
        return isbn;
    }

    private long add(int number, String title) throws Exception {
        String response = mockMvc.perform(post("/api/shelves/me/books").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isbn13\":\"" + register(number, title) + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JsonPath.<Number>read(response, "$.shelfBookId").longValue();
    }
}
