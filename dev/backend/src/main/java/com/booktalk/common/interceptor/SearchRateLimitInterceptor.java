package com.booktalk.common.interceptor;

import com.booktalk.auth.jwt.LoginMember;
import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 책 검색 호출 제한 (개발_적용_가이드.md 4장). 카카오 하루 쿼터를 한 사람이 다 쓰지 못하게 한다.
 * 회원은 계정, 비회원은 접속 IP(getRemoteAddr) 기준이다. X-Forwarded-For는 누구나 바꿔 보낼 수 있어 보지 않는다.
 * 넘으면 429 TOO_MANY_REQUESTS (예외는 전역 처리기가 api-spec.md 1.4 모양으로 바꾼다).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SearchRateLimitInterceptor implements HandlerInterceptor {

    private final SearchRateLimiter rateLimiter;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Long memberId = currentMemberId();
        String key = memberId != null ? "member:" + memberId : "ip:" + request.getRemoteAddr();
        if (!rateLimiter.tryAcquire(key, memberId != null)) {
            log.warn("책 검색 호출 제한 초과 key={}", key);
            response.setHeader(HttpHeaders.RETRY_AFTER, "60");
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS);
        }
        return true;
    }

    private static Long currentMemberId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof LoginMember member) {
            return member.memberId();
        }
        return null;
    }
}
