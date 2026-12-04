package com.booktalk.auth.dto;

/**
 * 가입 입력 규칙 (api-spec.md 2장). 가입 요청과 중복 확인 쿼리가 같은 규칙을 쓰도록 한곳에 둔다.
 */
public final class SignupRules {

    public static final int EMAIL_MAX = 100;
    public static final String EMAIL_SIZE_MESSAGE = "아이디는 100자 이하입니다.";
    public static final int NICKNAME_MAX = 20;
    public static final String NICKNAME_SIZE_MESSAGE = "닉네임은 20자 이하입니다.";

    public static final String REQUIRED_MESSAGE = "필수 입력입니다.";

    private SignupRules() {
    }
}
