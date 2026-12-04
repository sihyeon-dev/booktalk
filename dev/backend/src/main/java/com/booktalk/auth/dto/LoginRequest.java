package com.booktalk.auth.dto;

import com.booktalk.auth.validation.BCryptPasswordLength;
import jakarta.validation.constraints.NotBlank;

/** 로그인 요청의 필수 입력과 BCrypt 입력 한도를 검증한다. */
public record LoginRequest(
        @NotBlank(message = SignupRules.REQUIRED_MESSAGE) String email,
        @NotBlank(message = SignupRules.REQUIRED_MESSAGE) @BCryptPasswordLength String password
) {

    @Override
    public String toString() {
        return "LoginRequest[email=***, password=***]";
    }
}
