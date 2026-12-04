package com.booktalk.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.booktalk.auth.jwt.JwtTokenProvider;
import com.booktalk.member.entity.Member;
import com.booktalk.member.repository.MemberRepository;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * 마이페이지 W-17 (api-spec.md 2장, prd.md 4.1): 내 정보, 닉네임·비밀번호 변경, 내가 쓴 글·내 댓글.
 * 로컬 DB를 쓰므로 테스트마다 롤백한다. 글·댓글은 post 패키지 코드에 기대지 않도록 SQL로 바로 넣는다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MyPageControllerTest {

    static final String PASSWORD = "oldpass123";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    MemberRepository memberRepository;

    @Autowired
    JwtTokenProvider tokenProvider;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    JdbcTemplate jdbc;

    String suffix;
    Member me;
    Member other;
    String token;

    @BeforeEach
    void setUp() {
        suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        me = memberRepository.saveAndFlush(
                Member.join("me" + suffix + "@test.booktalk", passwordEncoder.encode(PASSWORD), "me" + suffix));
        other = memberRepository.saveAndFlush(
                Member.join("ot" + suffix + "@test.booktalk", passwordEncoder.encode(PASSWORD), "ot" + suffix));
        token = "Bearer " + tokenProvider.createAccessToken(me.getId(), me.getRole());
    }

    // ===== 권한 =====

    @Test
    void 토큰이_없으면_401_LOGIN_REQUIRED() throws Exception {
        mockMvc.perform(get("/api/members/me/posts"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_REQUIRED"));
        mockMvc.perform(patch("/api/members/me").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"새닉네임\"}"))
                .andExpect(status().isUnauthorized());
    }

    // ===== 내 정보 =====

    @Test
    void 마이페이지_내_정보에는_이메일과_가입일이_있다() throws Exception {
        mockMvc.perform(get("/api/members/me/profile").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberId").value(me.getId()))
                .andExpect(jsonPath("$.email").value("me" + suffix + "@test.booktalk"))
                .andExpect(jsonPath("$.nickname").value("me" + suffix))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.createdAt").exists());
    }

    // ===== 닉네임 =====

    @Test
    void 닉네임을_바꾸면_바뀐_내_정보를_돌려주고_내_정보에도_보인다() throws Exception {
        String nickname = "새" + suffix;
        patchNickname(nickname)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberId").value(me.getId()))
                .andExpect(jsonPath("$.nickname").value(nickname))
                .andExpect(jsonPath("$.role").value("USER"));
        mockMvc.perform(get("/api/members/me").header("Authorization", token))
                .andExpect(jsonPath("$.nickname").value(nickname));
    }

    @Test
    void 지금_닉네임과_같으면_중복이_아니라_그대로_200() throws Exception {
        patchNickname("me" + suffix)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nickname").value("me" + suffix));
    }

    @Test
    void 다른_회원의_닉네임이면_409_DUPLICATE_NICKNAME() throws Exception {
        patchNickname("ot" + suffix)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_NICKNAME"));
    }

    @Test
    void 닉네임이_저장_한도를_넘으면_400과_nickname_칸() throws Exception {
        patchNickname("책".repeat(21))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value("nickname"));
    }

    // ===== 비밀번호 =====

    @Test
    void 비밀번호를_바꾸면_204이고_새_비밀번호로_로그인된다() throws Exception {
        patchPassword(PASSWORD, "1", "1").andExpect(status().isNoContent());

        String email = "me" + suffix + "@test.booktalk";
        login(email, "1").andExpect(status().isOk());
        login(email, PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_FAILED"));
    }

    @Test
    void 현재_비밀번호가_틀리면_400_INVALID_INPUT이고_바뀌지_않는다() throws Exception {
        patchPassword("wrongpass1", "newpass456", "newpass456")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.message").value("현재 비밀번호가 올바르지 않습니다."));
        Member reloaded = memberRepository.findById(me.getId()).orElseThrow();
        assertThat(passwordEncoder.matches(PASSWORD, reloaded.getPassword())).isTrue();
    }

    @Test
    void 새_비밀번호_확인이_다르면_newPasswordConfirm_칸으로_알린다() throws Exception {
        patchPassword(PASSWORD, "newpass456", "newpass789")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("newPasswordConfirm"));
    }

    @Test
    void 새_비밀번호_규칙을_어기면_newPassword_칸으로_알린다() throws Exception {
        String longPassword = "책".repeat(25);
        patchPassword(PASSWORD, longPassword, longPassword)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("newPassword"));
    }

    // ===== 활동 내역 =====

    @Test
    void 내가_쓴_글은_내_글만_최신순이고_삭제된_글은_빠진다() throws Exception {
        long first = insertPost(me, "GENERAL", "첫 글");
        long second = insertPost(me, "RECOMMEND", "둘째 글");
        long deleted = insertPost(me, "GENERAL", "지운 글");
        jdbc.update("update post set deleted_at = now(6) where id = ?", deleted);
        insertPost(other, "GENERAL", "남의 글");

        mockMvc.perform(get("/api/members/me/posts").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.size").value(15))
                .andExpect(jsonPath("$.items[0].postId").value(second))
                .andExpect(jsonPath("$.items[0].category").value("RECOMMEND"))
                .andExpect(jsonPath("$.items[0].title").value("둘째 글"))
                .andExpect(jsonPath("$.items[0].commentCount").value(0))
                .andExpect(jsonPath("$.items[1].postId").value(first))
                .andExpect(jsonPath("$.items[1].category").value("GENERAL"));
    }

    @Test
    void 내_댓글은_글_제목과_함께_오고_삭제된_댓글과_삭제된_글의_댓글은_빠진다() throws Exception {
        long post = insertPost(other, "GENERAL", "남의 글");
        long deletedPost = insertPost(other, "GENERAL", "지운 글");
        long kept = insertComment(post, me, "남길 댓글");
        long deletedComment = insertComment(post, me, "지운 댓글");
        jdbc.update("update comment set deleted_at = now(6) where id = ?", deletedComment);
        insertComment(deletedPost, me, "지운 글의 댓글");
        jdbc.update("update post set deleted_at = now(6) where id = ?", deletedPost);
        insertComment(post, other, "남의 댓글");

        mockMvc.perform(get("/api/members/me/comments").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].commentId").value(kept))
                .andExpect(jsonPath("$.items[0].postId").value(post))
                .andExpect(jsonPath("$.items[0].postTitle").value("남의 글"))
                .andExpect(jsonPath("$.items[0].content").value("남길 댓글"));
    }

    @Test
    void 활동_내역_size는_15_30_50만_된다() throws Exception {
        mockMvc.perform(get("/api/members/me/comments").param("size", "20").header("Authorization", token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        mockMvc.perform(get("/api/members/me/posts").param("size", "30").param("page", "1")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(30))
                .andExpect(jsonPath("$.items").isEmpty());
    }

    // ===== 도우미 =====

    ResultActions patchNickname(String nickname) throws Exception {
        return mockMvc.perform(patch("/api/members/me").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nickname\":\"" + nickname + "\"}"));
    }

    ResultActions patchPassword(String current, String next, String confirm) throws Exception {
        return mockMvc.perform(patch("/api/members/me/password").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"" + current + "\",\"newPassword\":\"" + next
                        + "\",\"newPasswordConfirm\":\"" + confirm + "\"}"));
    }

    ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"));
    }

    long insertPost(Member writer, String category, String title) {
        GeneratedKeyHolder key = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement("insert into post (member_id, category, title, content, created_at, updated_at)"
                    + " values (?, ?, ?, '본문', now(6), now(6))", new String[] {"id"});
            ps.setLong(1, writer.getId());
            ps.setString(2, category);
            ps.setString(3, title);
            return ps;
        }, key);
        return key.getKey().longValue();
    }

    long insertComment(long postId, Member writer, String content) {
        GeneratedKeyHolder key = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement("insert into comment (post_id, member_id, content, created_at, updated_at)"
                    + " values (?, ?, ?, now(6), now(6))", new String[] {"id"});
            ps.setLong(1, postId);
            ps.setLong(2, writer.getId());
            ps.setString(3, content);
            return ps;
        }, key);
        return key.getKey().longValue();
    }
}
