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
        // 비어 있으면 각 칸의 @NotBlank가 알린다. 둘 다 있을 때만 비교한다.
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
