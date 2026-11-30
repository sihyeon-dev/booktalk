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
 * 값이 없으면(null·빈 문자열) 여기서는 통과시킨다. 서비스의 BookService.getOrCreateEdition이
 * 400 ISBN13_REQUIRED로 알리기 위해서다.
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
            // 값이 없는 경우는 여기서 막지 않는다. 본문의 isbn13이 비면 서비스가 400 ISBN13_REQUIRED로 알린다(api-spec.md 1.5).
            if (value == null || value.isBlank()) {
                return true;
            }
            return Isbn13.isValid(value);
        }
    }
}
