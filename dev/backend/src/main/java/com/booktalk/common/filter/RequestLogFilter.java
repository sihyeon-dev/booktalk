package com.booktalk.common.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 모든 요청을 한 줄로 남긴다: 메서드, 경로, 상태, 소요 시간, (있으면) 회원 id.
 * Security 필터 체인(기본 순서 -100)보다 앞에 두어 401·403으로 거절된 요청도 남긴다(개발_적용_가이드.md 3장, 7장).
 * 쿼리 문자열은 남기지 않는다(검색어·이메일 같은 개인 입력이 들어갈 수 있음).
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestLogFilter extends OncePerRequestFilter {

    /** JWT 필터가 인증에 성공하면 이 이름으로 회원 id를 요청 속성에 넣는다. */
    public static final String MEMBER_ID_ATTRIBUTE = "booktalk.memberId";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long start = System.currentTimeMillis();
        try {
            chain.doFilter(request, response);
        } finally {
            long elapsed = System.currentTimeMillis() - start;
            Object memberId = request.getAttribute(MEMBER_ID_ATTRIBUTE);
            log.info("{} {} {} {}ms member={}",
                    request.getMethod(), request.getRequestURI(), response.getStatus(), elapsed,
                    memberId == null ? "-" : memberId);
        }
    }

    /** CORS 사전 요청(OPTIONS)은 남기지 않는다. 실제 요청마다 한 번씩 따라와 로그만 두 배가 된다. */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return "OPTIONS".equalsIgnoreCase(request.getMethod());
    }
}
