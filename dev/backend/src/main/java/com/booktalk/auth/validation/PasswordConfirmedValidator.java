package com.booktalk.auth.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.Objects;

public class PasswordConfirmedValidator implements ConstraintValidator<PasswordConfirmed, PasswordConfirmable> {

    private String field;

    @Override
    public void initialize(PasswordConfirmed annotation) {
        this.field = annotation.field();
    }

    @Override
    public boolean isValid(PasswordConfirmable value, ConstraintValidatorContext context) {
        // 확인값이 필요한 요청은 @NotBlank로 검증한다. 여기서는 두 값이 있을 때 일치 여부만 본다.
        if (value == null || value.password() == null || value.passwordConfirm() == null) {
            return true;
        }
        if (Objects.equals(value.password(), value.passwordConfirm())) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addPropertyNode(field)
                .addConstraintViolation();
        return false;
    }
}
