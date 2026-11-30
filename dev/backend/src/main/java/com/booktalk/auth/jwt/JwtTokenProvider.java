package com.booktalk.auth.jwt;

import com.booktalk.member.entity.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Optional;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Component;

/**
 * 액세스 토큰 발급·검증 (api-spec.md 1.2): HS256, 12시간, 재발급 없음, 내용은 memberId(sub)와 role.
 * HTTP는 JwtAuthenticationFilter, STOMP CONNECT는 ChannelInterceptor가 같은 검증 메서드를 쓴다.
 */
@Component
public class JwtTokenProvider {

    private static final String ROLE_CLAIM = "role";

    private final SecretKey key;
    private final long validityMillis;

    public JwtTokenProvider(JwtProperties properties) {
        // HS256은 32바이트 이상 키가 필요하다. 짧으면 여기서 WeakKeyException으로 앱 시작이 실패한다.
        this.key = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
        this.validityMillis = properties.accessTokenValiditySeconds() * 1000;
    }

    public String createAccessToken(Long memberId, Role role) {
        Date now = new Date();
        return Jwts.builder()
                .subject(String.valueOf(memberId))
                .claim(ROLE_CLAIM, role.name())
                .issuedAt(now)
                .expiration(new Date(now.getTime() + validityMillis))
                .signWith(key)
                .compact();
    }

    public long getValiditySeconds() {
        return validityMillis / 1000;
    }

    /** 서명·만료·형식이 모두 맞으면 로그인 사용자, 아니면 빈 값 (어느 쪽이 틀렸는지는 구분하지 않음). */
    public Optional<LoginMember> parse(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build()
                    .parseSignedClaims(token)
                    .getPayload();
            Long memberId = Long.valueOf(claims.getSubject());
            Role role = Role.valueOf(claims.get(ROLE_CLAIM, String.class));
            return Optional.of(new LoginMember(memberId, role));
        } catch (JwtException | IllegalArgumentException | NullPointerException e) {
            return Optional.empty();
        }
    }
}
