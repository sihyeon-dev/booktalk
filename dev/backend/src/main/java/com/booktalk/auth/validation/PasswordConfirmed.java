package com.booktalk.auth.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 비밀번호와 비밀번호 확인이 같은지 본다. 클래스에 붙이지만 오류는 passwordConfirm 칸으로 보고해
 * 프론트가 그 입력칸 아래에 문구를 띄울 수 있게 한다(api-spec.md 1.4 errors).
 * 확인 칸 이름이 다른 요청(비밀번호 변경의 newPasswordConfirm)은 field로 바꾼다.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = PasswordConfirmedValidator.class)
public @interface PasswordConfirmed {

    String message() default "비밀번호가 일치하지 않습니다.";

    /** 오류를 붙일 칸 이름 */
    String field() default "passwordConfirm";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
