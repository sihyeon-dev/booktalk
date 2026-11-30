package com.booktalk.book.support;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 경로·본문의 isbn13 검증(Isbn13 규칙). 틀리면 400 INVALID_INPUT + errors[isbn13].
 * 대화방 개설·서재 담기·추천글 요청 DTO에서도 같은 어노테이션을 쓴다(api-spec.md 1.5).
 */
@Documented
@Constraint(validatedBy = ValidIsbn13.Validator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidIsbn13 {

    String message() default "올바른 ISBN13이 아닙니다.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<ValidIsbn13, String> {
        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            return Isbn13.isValid(value);
        }
    }
}
