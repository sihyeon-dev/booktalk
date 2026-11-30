package com.booktalk.auth.dto;

/**
 * 가입 입력 규칙 (api-spec.md 2장). 가입 요청과 중복 확인 쿼리가 같은 규칙을 쓰도록 한곳에 둔다.
 */
public final class SignupRules {

    public static final int EMAIL_MAX = 100;
    public static final String EMAIL_SIZE_MESSAGE = "이메일은 100자 이하입니다.";
    public static final String EMAIL_FORMAT_MESSAGE = "이메일 형식이 아닙니다.";

    /** 2~12자, 한글·영문·숫자만 (공백·특수문자 불가) */
    public static final String NICKNAME_PATTERN = "^[가-힣A-Za-z0-9]{2,12}$";
    public static final String NICKNAME_MESSAGE = "닉네임은 2~12자의 한글·영문·숫자만 쓸 수 있습니다.";

    /** 8~20자, 영문과 숫자를 각각 1자 이상 (특수문자 허용, 공백 불가) */
    public static final String PASSWORD_PATTERN = "^(?=.*[A-Za-z])(?=.*\\d)\\S{8,20}$";
    public static final String PASSWORD_MESSAGE = "비밀번호는 8~20자이며 영문과 숫자를 모두 포함해야 합니다.";

    public static final String REQUIRED_MESSAGE = "필수 입력입니다.";

    private SignupRules() {
    }
}
