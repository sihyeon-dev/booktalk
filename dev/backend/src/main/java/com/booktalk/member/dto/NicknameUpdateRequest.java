package com.booktalk.member.dto;

import com.booktalk.auth.dto.SignupRules;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** 닉네임 변경 PATCH /api/members/me (api-spec.md 2장). 규칙은 가입과 같은 SignupRules. */
public record NicknameUpdateRequest(
        @NotBlank(message = SignupRules.REQUIRED_MESSAGE)
        @Pattern(regexp = SignupRules.NICKNAME_PATTERN, message = SignupRules.NICKNAME_MESSAGE)
        String nickname
) {
}
