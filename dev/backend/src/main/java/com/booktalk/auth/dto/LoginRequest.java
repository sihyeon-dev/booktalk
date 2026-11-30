package com.booktalk.auth.dto;

import jakarta.validation.constraints.NotBlank;

/** 로그인 요청. 형식 규칙은 보지 않고 비었는지만 본다(틀린 값은 LOGIN_FAILED로 똑같이 처리). */
public record LoginRequest(
        @NotBlank(message = SignupRules.REQUIRED_MESSAGE) String email,
        @NotBlank(message = SignupRules.REQUIRED_MESSAGE) String password
) {

    @Override
    public String toString() {
        return "LoginRequest[email=***, password=***]";
    }
}
