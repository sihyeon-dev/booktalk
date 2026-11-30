package com.booktalk.auth.jwt;

import com.booktalk.common.filter.RequestLogFilter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authorization: Bearer 토큰을 읽어 로그인 사용자를 세팅한다. 판정(401·403)은 하지 않는다.
 * 토큰이 없거나 틀리면 비회원으로 그냥 넘기고, 회원 전용 경로라면 Security 경로 규칙이 401을 낸다.
 * 그래서 "누구나" API에 만료된 토큰을 붙여도 비회원 기준으로 응답한다(api-spec.md 1.2).
 *
 * @Component로 등록하지 않는다. 등록하면 서블릿 필터로 한 번, Security 체인에서 한 번 더 돈다.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenProvider tokenProvider;

    public JwtAuthenticationFilter(JwtTokenProvider tokenProvider) {
        this.tokenProvider = tokenProvider;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(BEARER_PREFIX)) {
            tokenProvider.parse(header.substring(BEARER_PREFIX.length()))
                    .ifPresent(member -> authenticate(request, member));
        }
        chain.doFilter(request, response);
    }

    private void authenticate(HttpServletRequest request, LoginMember member) {
        var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + member.role().name()));
        var authentication = UsernamePasswordAuthenticationToken.authenticated(member, null, authorities);
        SecurityContextHolder.getContext().setAuthentication(authentication);
        // 요청 로그 필터는 Security 체인 바깥이라 SecurityContext가 이미 비워진 뒤에 기록한다. 요청 속성으로 넘긴다.
        request.setAttribute(RequestLogFilter.MEMBER_ID_ATTRIBUTE, member.memberId());
    }
}
