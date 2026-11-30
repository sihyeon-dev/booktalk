package com.booktalk.auth.dto;

import com.booktalk.auth.validation.PasswordConfirmable;
import com.booktalk.auth.validation.PasswordConfirmed;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 회원가입 요청 (api-spec.md 2장). 규칙은 SignupRules. */
@PasswordConfirmed
public record SignupRequest(
        @NotBlank(message = SignupRules.REQUIRED_MESSAGE)
        @Email(message = SignupRules.EMAIL_FORMAT_MESSAGE)
        @Size(max = SignupRules.EMAIL_MAX, message = SignupRules.EMAIL_SIZE_MESSAGE)
        String email,

        @NotBlank(message = SignupRules.REQUIRED_MESSAGE)
        @Pattern(regexp = SignupRules.NICKNAME_PATTERN, message = SignupRules.NICKNAME_MESSAGE)
        String nickname,

        @NotBlank(message = SignupRules.REQUIRED_MESSAGE)
        @Pattern(regexp = SignupRules.PASSWORD_PATTERN, message = SignupRules.PASSWORD_MESSAGE)
        String password,

        @NotBlank(message = SignupRules.REQUIRED_MESSAGE)
        String passwordConfirm
) implements PasswordConfirmable {

    /** 비밀번호·이메일이 로그에 남지 않게 가린다(개발_적용_가이드.md 7장). */
    @Override
    public String toString() {
        return "SignupRequest[email=***, nickname=" + nickname + ", password=***]";
    }
}
