package com.booktalk.member.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.booktalk.auth.jwt.JwtTokenProvider;
import com.booktalk.member.entity.Member;
import com.booktalk.member.entity.Role;
import com.booktalk.member.repository.MemberRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** 내 정보 GET /api/members/me (api-spec.md 2장). 로컬 DB를 쓰므로 테스트마다 롤백한다. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MemberControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    MemberRepository memberRepository;

    @Autowired
    JwtTokenProvider tokenProvider;

    @Test
    void 토큰_없이_내_정보는_401_LOGIN_REQUIRED() throws Exception {
        mockMvc.perform(get("/api/members/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_REQUIRED"));
    }

    @Test
    void 관리자로_바뀌면_예전_토큰으로도_내_정보에는_ADMIN이_보인다() throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        Member member = memberRepository.saveAndFlush(
                Member.join("m" + suffix + "@test.booktalk", "hash", "m" + suffix));
        String userToken = tokenProvider.createAccessToken(member.getId(), Role.USER);
        // db/03_make_admin.sql과 같은 효과 (엔티티에 권한 변경 메서드를 열지 않으므로 테스트에서만 직접 바꿈)
        ReflectionTestUtils.setField(member, "role", Role.ADMIN);
        memberRepository.saveAndFlush(member);

        mockMvc.perform(get("/api/members/me").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    void 토큰은_맞지만_회원이_없으면_401_LOGIN_REQUIRED() throws Exception {
        String token = tokenProvider.createAccessToken(Long.MAX_VALUE, Role.USER);

        mockMvc.perform(get("/api/members/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_REQUIRED"));
    }
}
