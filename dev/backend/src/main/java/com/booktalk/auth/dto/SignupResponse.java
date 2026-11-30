package com.booktalk.auth.dto;

import com.booktalk.member.entity.Member;

/** 회원가입 응답 (api-spec.md 2장). 토큰은 주지 않는다. */
public record SignupResponse(Long memberId, String email, String nickname) {

    public static SignupResponse from(Member member) {
        return new SignupResponse(member.getId(), member.getEmail(), member.getNickname());
    }
}
