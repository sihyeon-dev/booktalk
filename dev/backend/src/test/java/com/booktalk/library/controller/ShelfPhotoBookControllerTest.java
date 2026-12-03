package com.booktalk.library.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.booktalk.auth.jwt.JwtTokenProvider;
import com.booktalk.book.repository.WorkRankRow;
import com.booktalk.book.repository.WorkRankingRepository;
import com.booktalk.library.service.LibraryService;
import com.booktalk.member.entity.Member;
import com.booktalk.member.entity.Role;
import com.booktalk.member.repository.MemberRepository;
import com.jayway.jsonpath.JsonPath;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import org.hamcrest.Matchers;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 사진으로 책 등록 (shelf-3d.md 5.2 B안·B-2, api-spec.md 5.1): 사진·제목만으로 담기, 읽기 상태, 같은 책 두 번,
 * 입력 오류(사진·제목 없음, 형식), 비회원, 빼기 때 파일 정리, 책 메뉴 순위에서 빠지는지.
 * 업로드 폴더는 임시 폴더로 바꿔 실제 uploads/를 건드리지 않는다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ShelfPhotoBookControllerTest {

    private static final Path UPLOAD_DIR = createTempDir();
    private static final byte[] PNG = withTail(new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A});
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
    WorkRankingRepository workRankingRepository;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    TransactionTemplate transactionTemplate;

    private final List<Long> memberIds = new ArrayList<>();
    private String token;

    @BeforeEach
    void setUp() {
        token = bearer(newMember().getId());
    }

    @AfterEach
    void cleanUp() throws IOException {
        for (Long id : memberIds) {
            jdbcTemplate.update("DELETE sb FROM shelf_book sb JOIN bookshelf b ON b.id = sb.bookshelf_id WHERE b.member_id = ?", id);
            jdbcTemplate.update("DELETE si FROM shelf_item si JOIN bookshelf b ON b.id = si.bookshelf_id WHERE b.member_id = ?", id);
            jdbcTemplate.update("DELETE FROM bookshelf WHERE member_id = ?", id);
            jdbcTemplate.update("DELETE e FROM edition e JOIN work w ON w.id = e.work_id WHERE w.owner_member_id = ?", id);
            jdbcTemplate.update("DELETE FROM work WHERE owner_member_id = ?", id);
            jdbcTemplate.update("DELETE FROM member WHERE id = ?", id);
        }
        clearDir(UPLOAD_DIR);
    }

    @AfterAll
    static void removeUploadDir() throws IOException {
        clearDir(UPLOAD_DIR);
        Files.deleteIfExists(UPLOAD_DIR);
    }

    @Test
    void 사진과_제목만으로_책을_담으면_ISBN_없는_책이_올린_사진_표지로_담긴다() throws Exception {
        String body = register(photo(), "  내가 찍은 책  ", "홍길동, 김철수", "READING")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.book.isbn13").value((Object) null))
                .andExpect(jsonPath("$.book.title").value("내가 찍은 책"))
                .andExpect(jsonPath("$.book.author").value("홍길동, 김철수"))
                .andExpect(jsonPath("$.book.workId").isNumber())
                .andExpect(jsonPath("$.readStatus").value("READING"))
                .andExpect(jsonPath("$.coverSource").value("UPLOAD"))
                .andExpect(jsonPath("$.spineColor").isString())
                .andReturn().getResponse().getContentAsString();
        String coverUrl = JsonPath.read(body, "$.coverUrl");
        assertThat(coverUrl).startsWith("/files/covers/").endsWith(".png");
        assertThat(Files.exists(UPLOAD_DIR.resolve(coverUrl.substring("/files/".length())))).isTrue();

        mockMvc.perform(get("/api/shelves/me/books").header("Authorization", token))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].book.title").value("내가 찍은 책"));
        mockMvc.perform(get("/api/shelves/me").header("Authorization", token))
                .andExpect(jsonPath("$.stats.bookCount").value(1));
    }

    @Test
    void 완독으로_담으면_완독_1회이고_읽기_상태를_생략하면_읽기_전이다() throws Exception {
        register(photo(), "다 읽은 책", null, "DONE")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.readStatus").value("DONE"))
                .andExpect(jsonPath("$.readCount").value(1));
        register(photo(), "아직 안 읽은 책", null, null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.readStatus").value("BEFORE"))
                .andExpect(jsonPath("$.book.author").value((Object) null));
    }

    @Test
    void 같은_제목을_두_번_등록해도_따로_담긴다() throws Exception {
        Integer first = JsonPath.read(register(photo(), "같은 책", null, null).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.book.workId");
        Integer second = JsonPath.read(register(photo(), "같은 책", null, null).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.book.workId");
        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void 사진이나_제목이_없거나_형식이_틀리면_400이고_파일이_남지_않는다() throws Exception {
        mockMvc.perform(multipart("/api/shelves/me/books/photo").param("title", "제목").header("Authorization", token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        register(photo(), "   ", null, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        register(photo(), "가".repeat(201), null, null)
                .andExpect(status().isBadRequest());
        register(photo(), "제목", "나".repeat(101), null)
                .andExpect(status().isBadRequest());
        register(new MockMultipartFile("file", "a.gif", "image/gif", GIF), "제목", null, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_FILE_TYPE"));
        try (Stream<Path> files = Files.walk(UPLOAD_DIR)) {
            assertThat(files.filter(Files::isRegularFile)).isEmpty();
        }
        mockMvc.perform(get("/api/shelves/me/books").header("Authorization", token))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void 비회원은_401() throws Exception {
        mockMvc.perform(multipart("/api/shelves/me/books/photo").file(photo()).param("title", "제목"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void 사진_책을_빼면_사진_파일도_지운다() throws Exception {
        String body = register(photo(), "뺄 책", null, null).andReturn().getResponse().getContentAsString();
        Integer id = JsonPath.read(body, "$.shelfBookId");
        String coverUrl = JsonPath.read(body, "$.coverUrl");
        mockMvc.perform(delete("/api/shelves/me/books/" + id).header("Authorization", token))
                .andExpect(status().isNoContent());
        assertThat(Files.exists(UPLOAD_DIR.resolve(coverUrl.substring("/files/".length())))).isFalse();
    }

    @Test
    void 사진_책은_많이_완독한_책_순위에_나오지_않는다() throws Exception {
        Integer workId = JsonPath.read(register(photo(), "순위에 없는 책", null, "DONE")
                .andReturn().getResponse().getContentAsString(), "$.book.workId");
        List<Long> ranked = workRankingRepository.findMostRead(10_000).stream().map(WorkRankRow::getWorkId).toList();
        assertThat(ranked).doesNotContain(workId.longValue());
    }

    @Test
    void 진짜_사진이면_책등_색이_표지의_대표_색이고_표지를_바꾸면_따라_바뀌며_되돌리면_팔레트_색이다() throws Exception {
        // shelf-3d.md 5.2 "책등 색": 흰 여백보다 표지의 대표 색을 고른다
        String body = register(realPhoto(new Color(0x9B, 0x1C, 0x2C)), "빨간 책", null, null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.spineColor").value("#9B1C2C"))
                .andReturn().getResponse().getContentAsString();
        Integer shelfBookId = JsonPath.read(body, "$.shelfBookId");

        mockMvc.perform(multipart("/api/shelves/me/books/" + shelfBookId + "/cover")
                        .file(realPhoto(new Color(0x1F, 0x3A, 0x8A))).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coverSource").value("UPLOAD"))
                .andExpect(jsonPath("$.spineColor").value("#1F3A8A"));

        mockMvc.perform(patch("/api/shelves/me/books/" + shelfBookId).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"coverSource\":\"NONE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coverSource").value("NONE"))
                .andExpect(jsonPath("$.spineColor").value(Matchers.in(List.of(
                        "#2E4A6B", "#7A2E3A", "#2F5D50", "#C9A24A", "#D9CBB0", "#4B3F6B", "#A4512F", "#8FA7A0"))));
    }

    @Test
    void 이미지로_읽을_수_없는_사진이면_책등은_팔레트_색이다() throws Exception {
        register(photo(), "읽을 수 없는 사진", null, null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.spineColor").value(Matchers.in(List.of(
                        "#2E4A6B", "#7A2E3A", "#2F5D50", "#C9A24A", "#D9CBB0", "#4B3F6B", "#A4512F", "#8FA7A0"))));
    }

    private ResultActions register(MockMultipartFile file, String title, String author, String readStatus)
            throws Exception {
        MockMultipartHttpServletRequestBuilder request = multipart("/api/shelves/me/books/photo").file(file);
        if (title != null) {
            request.param("title", title);
        }
        if (author != null) {
            request.param("author", author);
        }
        if (readStatus != null) {
            request.param("readStatus", readStatus);
        }
        return mockMvc.perform(request.header("Authorization", token));
    }

    /** 흰 여백 가운데에 body 색 표지가 있는 진짜 PNG 사진 */
    private static MockMultipartFile realPhoto(Color body) throws IOException {
        BufferedImage image = new BufferedImage(60, 90, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, 60, 90);
        g.setColor(body);
        g.fillRect(12, 10, 36, 70);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return new MockMultipartFile("file", "표지.png", "image/png", out.toByteArray());
    }

    private static MockMultipartFile photo() {
        return new MockMultipartFile("file", "표지.png", "image/png", PNG);
    }

    private Member newMember() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        Member member = transactionTemplate.execute(status -> {
            Member saved = memberRepository.save(
                    Member.join("photo-" + suffix + "@test.booktalk", "hash", "photo-" + suffix));
            libraryService.createShelf(saved);
            return saved;
        });
        memberIds.add(member.getId());
        return member;
    }

    private String bearer(Long id) {
        return "Bearer " + tokenProvider.createAccessToken(id, Role.USER);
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
            return Files.createTempDirectory("booktalk-photo-test");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static byte[] withTail(byte[] head) {
        byte[] bytes = Arrays.copyOf(head, head.length + 64);
        Arrays.fill(bytes, head.length, bytes.length, (byte) 7);
        return bytes;
    }
}
