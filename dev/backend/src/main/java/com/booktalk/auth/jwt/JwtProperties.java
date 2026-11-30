package com.booktalk.auth.jwt;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** application.yml의 booktalk.jwt (secret은 .env.local의 JWT_SECRET). */
@ConfigurationProperties(prefix = "booktalk.jwt")
public record JwtProperties(String secret, long accessTokenValiditySeconds) {
}
