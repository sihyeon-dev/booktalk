package com.booktalk.member.dto;

import com.booktalk.auth.dto.SignupRules;
import com.booktalk.auth.validation.PasswordConfirmable;
import com.booktalk.auth.validation.PasswordConfirmed;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * 비밀번호 변경 PATCH /api/members/me/password (api-spec.md 2장). 새 비밀번호 규칙은 가입과 같다.
 * 확인이 다르면 newPasswordConfirm 칸으로, 현재 비밀번호가 틀리면 서비스가 400 INVALID_INPUT으로 알린다.
 */
@PasswordConfirmed(field = "newPasswordConfirm")
public record PasswordChangeRequest(
        @NotBlank(message = SignupRules.REQUIRED_MESSAGE)
        String currentPassword,

        @NotBlank(message = SignupRules.REQUIRED_MESSAGE)
        @Pattern(regexp = SignupRules.PASSWORD_PATTERN, message = SignupRules.PASSWORD_MESSAGE)
        String newPassword,

        @NotBlank(message = SignupRules.REQUIRED_MESSAGE)
        String newPasswordConfirm
) implements PasswordConfirmable {

    @Override
    public String password() {
        return newPassword;
    }

    @Override
    public String passwordConfirm() {
        return newPasswordConfirm;
    }

    /** 비밀번호가 로그에 남지 않게 가린다(개발_적용_가이드.md 7장). */
    @Override
    public String toString() {
        return "PasswordChangeRequest[***]";
    }
}
