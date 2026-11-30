package com.booktalk.auth.dto;

import com.booktalk.member.dto.MemberResponse;

/** 로그인 응답 (api-spec.md 2장). expiresIn은 초 단위. */
public record LoginResponse(String accessToken, String tokenType, long expiresIn, MemberResponse member) {

    public static LoginResponse bearer(String accessToken, long expiresIn, MemberResponse member) {
        return new LoginResponse(accessToken, "Bearer", expiresIn, member);
    }
}
