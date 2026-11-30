package com.booktalk.auth.validation;

/** @PasswordConfirmed를 붙일 요청 DTO가 구현한다. */
public interface PasswordConfirmable {

    String password();

    String passwordConfirm();
}
