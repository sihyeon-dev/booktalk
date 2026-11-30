package com.booktalk.common.exception;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * 모든 오류 응답의 모양 (api-spec.md 1.4). 전역 처리기, Security 401·403 처리기,
 * STOMP 오류 처리기가 모두 이 모양으로 돌려준다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(
        int status,
        String code,
        String message,
        LocalDateTime timestamp,
        List<FieldError> errors
) {

    public record FieldError(String field, String message) {
    }

    public static ErrorResponse of(ErrorCode errorCode) {
        return of(errorCode, errorCode.getMessage());
    }

    public static ErrorResponse of(ErrorCode errorCode, String message) {
        return new ErrorResponse(errorCode.getStatus().value(), errorCode.name(), message, now(), null);
    }

    public static ErrorResponse invalidInput(List<FieldError> errors) {
        ErrorCode code = ErrorCode.INVALID_INPUT;
        return new ErrorResponse(code.getStatus().value(), code.name(), code.getMessage(), now(), errors);
    }

    private static LocalDateTime now() {
        return LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
    }
}
