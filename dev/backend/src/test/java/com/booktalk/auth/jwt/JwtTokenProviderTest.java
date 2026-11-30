package com.booktalk.auth.jwt;

import static org.assertj.core.api.Assertions.assertThat;

import com.booktalk.member.entity.Role;
import org.junit.jupiter.api.Test;

class JwtTokenProviderTest {

    private static final String SECRET = "test-secret-key-for-booktalk-jwt-0123456789";

    private final JwtTokenProvider provider = new JwtTokenProvider(new JwtProperties(SECRET, 43200));

    @Test
    void 발급한_토큰을_검증하면_회원_id와_권한이_나온다() {
        String token = provider.createAccessToken(7L, Role.ADMIN);

        assertThat(provider.parse(token)).contains(new LoginMember(7L, Role.ADMIN));
    }

    @Test
    void 다른_키로_서명한_토큰은_거절한다() {
        JwtTokenProvider other = new JwtTokenProvider(
                new JwtProperties("another-secret-key-for-booktalk-jwt-9876543210", 43200));
        String token = other.createAccessToken(7L, Role.USER);

        assertThat(provider.parse(token)).isEmpty();
    }

    @Test
    void 만료된_토큰은_거절한다() {
        JwtTokenProvider expired = new JwtTokenProvider(new JwtProperties(SECRET, -10));
        String token = expired.createAccessToken(7L, Role.USER);

        assertThat(provider.parse(token)).isEmpty();
    }

    @Test
    void 형식이_틀린_토큰은_거절한다() {
        assertThat(provider.parse("not-a-jwt")).isEmpty();
        assertThat(provider.parse("")).isEmpty();
    }
}
