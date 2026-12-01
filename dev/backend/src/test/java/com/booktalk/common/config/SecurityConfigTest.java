package com.booktalk.common.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.booktalk.auth.jwt.JwtTokenProvider;
import com.booktalk.member.entity.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 경로 권한표(api-spec.md 10장)와 401·403 오류 모양(api-spec.md 1.4) 확인.
 * 아직 컨트롤러가 없는 경로로 확인하므로 Security를 통과하면 404 NOT_FOUND가 나온다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SecurityConfigTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtTokenProvider tokenProvider;

    @Test
    void 토큰_없이_회원_경로는_401_LOGIN_REQUIRED() throws Exception {
        mockMvc.perform(get("/api/members/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_REQUIRED"));
    }

    @Test
    void 회원_토큰이면_회원_경로를_통과한다() throws Exception {
        // 아직 만들지 않은 회원 경로로 본다. /api/members/me는 구현돼 DB의 회원 유무에 따라 결과가 달라진다.
        mockMvc.perform(get("/api/members/me/unknown").header("Authorization", bearer(Role.USER)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void 일반_회원이_관리자_경로면_403_FORBIDDEN() throws Exception {
        mockMvc.perform(get("/api/admin/reports").header("Authorization", bearer(Role.USER)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void 관리자_토큰이면_관리자_경로를_통과한다() throws Exception {
        // S3에서 관리자 신고 목록이 생겨 404(경로 없음) 대신 200이 된다. 통과 여부만 본다.
        mockMvc.perform(get("/api/admin/reports").header("Authorization", bearer(Role.ADMIN)))
                .andExpect(status().isOk());
    }

    @Test
    void 누구나_경로는_토큰_없이_통과한다() throws Exception {
        mockMvc.perform(get("/api/rooms"))
                .andExpect(status().isOk());
    }

    @Test
    void 누구나_경로에_틀린_토큰을_붙여도_비회원으로_통과한다() throws Exception {
        mockMvc.perform(get("/api/rooms").header("Authorization", "Bearer broken"))
                .andExpect(status().isOk());
    }

    @Test
    void 내_서재는_shelves_id보다_먼저_걸려_로그인이_필요하다() throws Exception {
        mockMvc.perform(get("/api/shelves/me"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/shelves/3"))
                .andExpect(status().isNotFound());
    }

    private String bearer(Role role) {
        return "Bearer " + tokenProvider.createAccessToken(1L, role);
    }
}
