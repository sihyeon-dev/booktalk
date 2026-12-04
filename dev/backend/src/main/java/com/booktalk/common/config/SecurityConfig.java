package com.booktalk.common.config;

import com.booktalk.auth.jwt.JwtAuthenticationFilter;
import com.booktalk.auth.jwt.JwtTokenProvider;
import com.booktalk.common.security.SecurityErrorHandlers;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * 세션 없는 JWT 인증 + 경로 권한표(api-spec.md 10장) + CORS(개발_적용_가이드.md 3장, 8장).
 * 여기서는 "로그인했는가, 관리자인가"만 본다. 방장·작성자·서재 주인 확인은 서비스가 한다.
 */
@Configuration
public class SecurityConfig {

    /** 비회원도 볼 수 있는 GET 경로 (api-spec.md 10장 permitAll) */
    private static final String[] PUBLIC_GET = {
            "/api/books/**",
            "/api/works/*/rooms",
            "/api/works/*/posts",
            "/api/works/most-talked",
            "/api/works/most-read",
            "/api/rooms",
            "/api/rooms/*",
            "/api/shelves",
            "/api/shelves/*",
            "/api/shelves/*/books",
            "/api/shelves/*/guestbook",
            "/api/posts/**",
            "/api/notices/**",
            "/files/**",
            "/api/shelves/*/stats",
            "/api/shelves/by-member/*"
    };

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtTokenProvider tokenProvider,
                                                   SecurityErrorHandlers errorHandlers) throws Exception {
        http
                // 토큰을 Authorization 헤더로만 보내고 쿠키 인증을 쓰지 않으므로 CSRF 보호가 필요 없다.
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .cors(cors -> {})
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // 오류가 /error로 다시 보내질 때 401로 덮이지 않게 한다.
                        .requestMatchers("/error").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        // 브라우저 WebSocket은 업그레이드 요청에 헤더를 못 붙인다. 인증은 STOMP CONNECT에서 한다.
                        .requestMatchers("/ws/**").permitAll()
                        .requestMatchers("/api/auth/**").permitAll()
                        // /api/shelves/{id}보다 먼저 등록해 permitAll에 걸리지 않게 한다(api-spec.md 10장).
                        .requestMatchers("/api/shelves/me", "/api/shelves/me/**").authenticated()
                        .requestMatchers(HttpMethod.GET, PUBLIC_GET).permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().permitAll())
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(errorHandlers.entryPoint())
                        .accessDeniedHandler(errorHandlers.accessDeniedHandler()))
                .addFilterBefore(new JwtAuthenticationFilter(tokenProvider),
                        UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(CorsProperties corsProperties) {
        CorsConfiguration config = new CorsConfiguration();
        // 패턴으로 등록해 WebSocket(WebSocketConfig)과 같은 목록·같은 규칙을 쓴다. 정확한 주소도 그대로 패턴으로 통한다.
        config.setAllowedOriginPatterns(corsProperties.allowedOrigins());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        // 쿠키를 쓰지 않으므로 자격 증명(쿠키) 전송은 허용하지 않는다.
        config.setAllowCredentials(false);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        source.registerCorsConfiguration("/files/**", config);
        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
