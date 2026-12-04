package com.booktalk.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.booktalk.library.repository.BookshelfRepository;
import com.booktalk.member.repository.MemberRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * 회원 API를 Security·검증·전역 예외 처리기·DB까지 실제로 거쳐 확인한다(api-spec.md 2장).
 * 로컬 DB를 쓰므로 테스트마다 롤백하고, 이메일·닉네임은 매번 새로 만든다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthControllerTest {

    private static final String PASSWORD = "abcd1234";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    MemberRepository memberRepository;

    @Autowired
    BookshelfRepository bookshelfRepository;

    @Test
    void 가입하면_201과_회원_정보를_주고_서재가_생기며_비밀번호는_해시로_저장된다() throws Exception {
        String email = uniqueEmail();
        String nickname = uniqueNickname();

        mockMvc.perform(signup(email, nickname, PASSWORD, PASSWORD))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.memberId").isNumber())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.nickname").value(nickname))
                .andExpect(jsonPath("$.password").doesNotExist());

        var member = memberRepository.findByEmail(email).orElseThrow();
        assertThat(member.getPassword()).startsWith("$2").isNotEqualTo(PASSWORD);
        assertThat(bookshelfRepository.findByMemberId(member.getId())).isPresent();
    }

    @Test
    void 중복_확인은_가입_전후로_available이_바뀐다() throws Exception {
        String email = uniqueEmail();
        String nickname = uniqueNickname();

        mockMvc.perform(get("/api/auth/check-email").param("email", email))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true));
        mockMvc.perform(signup(email, nickname, PASSWORD, PASSWORD)).andExpect(status().isCreated());

        mockMvc.perform(get("/api/auth/check-email").param("email", email))
                .andExpect(jsonPath("$.available").value(false));
        mockMvc.perform(get("/api/auth/check-nickname").param("nickname", nickname))
                .andExpect(jsonPath("$.available").value(false));
    }

    @Test
    void 중복_확인도_저장_한도를_넘으면_400_INVALID_INPUT() throws Exception {
        mockMvc.perform(get("/api/auth/check-nickname").param("nickname", "책".repeat(21)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value("nickname"));
        mockMvc.perform(get("/api/auth/check-email").param("email", "a".repeat(101)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("email"));
    }

    @Test
    void 같은_이메일로_다시_가입하면_409_DUPLICATE_EMAIL() throws Exception {
        String email = uniqueEmail();
        mockMvc.perform(signup(email, uniqueNickname(), PASSWORD, PASSWORD)).andExpect(status().isCreated());

        mockMvc.perform(signup(email, uniqueNickname(), PASSWORD, PASSWORD))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_EMAIL"));
    }

    @Test
    void 같은_닉네임으로_다시_가입하면_409_DUPLICATE_NICKNAME() throws Exception {
        String nickname = uniqueNickname();
        mockMvc.perform(signup(uniqueEmail(), nickname, PASSWORD, PASSWORD)).andExpect(status().isCreated());

        mockMvc.perform(signup(uniqueEmail(), nickname, PASSWORD, PASSWORD))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_NICKNAME"));
    }

    @Test
    void 입력_규칙을_어기면_틀린_칸마다_errors를_준다() throws Exception {
        String longPassword = "책".repeat(25);
        mockMvc.perform(signup(" ", "책".repeat(21), longPassword, longPassword))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[*].field")
                        .value(containsInAnyOrder("email", "nickname", "password")));
    }

    @Test
    void 일반_아이디와_짧은_비밀번호로_확인_없이_가입하고_로그인한다() throws Exception {
        String identifier = UUID.randomUUID().toString();
        String nickname = "책! " + identifier.substring(0, 8);
        String password = "1";
        mockMvc.perform(get("/api/auth/check-email").param("email", identifier))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true));

        String body = objectMapper.writeValueAsString(
                java.util.Map.of("email", identifier, "nickname", nickname, "password", password));
        mockMvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        mockMvc.perform(login(identifier, password))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.member.nickname").value(nickname));
    }

    @Test
    void 비밀번호_확인이_다르면_passwordConfirm_칸으로_알린다() throws Exception {
        mockMvc.perform(signup(uniqueEmail(), uniqueNickname(), PASSWORD, "abcd12345"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("passwordConfirm")))
                .andExpect(jsonPath("$.errors[0].message").value("비밀번호가 일치하지 않습니다."));
    }

    @Test
    void 로그인하면_토큰을_받고_그_토큰으로_내_정보를_본다() throws Exception {
        String email = uniqueEmail();
        String nickname = uniqueNickname();
        mockMvc.perform(signup(email, nickname, PASSWORD, PASSWORD)).andExpect(status().isCreated());

        String body = mockMvc.perform(login(email, PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(43200))
                .andExpect(jsonPath("$.member.nickname").value(nickname))
                .andExpect(jsonPath("$.member.role").value("USER"))
                .andReturn().getResponse().getContentAsString();
        JsonNode json = objectMapper.readTree(body);
        String token = json.get("accessToken").asString();

        mockMvc.perform(get("/api/members/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberId").value(json.get("member").get("memberId").asLong()))
                .andExpect(jsonPath("$.nickname").value(nickname))
                .andExpect(jsonPath("$.role").value("USER"));
    }

    @Test
    void 비밀번호가_틀리거나_없는_이메일이면_401_LOGIN_FAILED() throws Exception {
        String email = uniqueEmail();
        mockMvc.perform(signup(email, uniqueNickname(), PASSWORD, PASSWORD)).andExpect(status().isCreated());

        mockMvc.perform(login(email, "wrong1234"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_FAILED"));
        mockMvc.perform(login(uniqueEmail(), PASSWORD))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_FAILED"));
    }

    private org.springframework.test.web.servlet.RequestBuilder signup(
            String email, String nickname, String password, String passwordConfirm) {
        String body = objectMapper.writeValueAsString(java.util.Map.of(
                "email", email, "nickname", nickname, "password", password, "passwordConfirm", passwordConfirm));
        return post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private org.springframework.test.web.servlet.RequestBuilder login(String email, String password) {
        String body = objectMapper.writeValueAsString(java.util.Map.of("email", email, "password", password));
        return post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private String uniqueEmail() {
        return "t" + UUID.randomUUID().toString().substring(0, 8) + "@test.booktalk";
    }

    /** 2~12자 한글·영문·숫자 */
    private String uniqueNickname() {
        return "t" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }
}
