package com.booktalk.common.security;

import com.booktalk.common.exception.ErrorCode;
import com.booktalk.common.exception.ErrorResponse;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.MediaType;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * Security 경로 규칙에서 거절된 요청은 @RestControllerAdvice에 닿지 않는다.
 * 같은 오류 JSON(api-spec.md 1.4)을 여기서 직접 쓴다(개발_적용_가이드.md 5장).
 */
@Component
public class SecurityErrorHandlers {

    private final ObjectMapper objectMapper;

    public SecurityErrorHandlers(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /** 토큰 없음·만료·위조로 회원 경로 호출 → 401 LOGIN_REQUIRED */
    public AuthenticationEntryPoint entryPoint() {
        return (request, response, e) -> write(response, ErrorCode.LOGIN_REQUIRED);
    }

    /** 로그인은 했지만 권한 없음(일반 회원이 /api/admin/**) → 403 FORBIDDEN */
    public AccessDeniedHandler accessDeniedHandler() {
        return (request, response, e) -> write(response, ErrorCode.FORBIDDEN);
    }

    private void write(HttpServletResponse response, ErrorCode code) throws IOException {
        response.setStatus(code.getStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(objectMapper.writeValueAsString(ErrorResponse.of(code)));
    }
}
