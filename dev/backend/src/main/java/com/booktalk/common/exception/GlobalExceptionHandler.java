package com.booktalk.common.exception;

import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.apache.tomcat.util.http.InvalidParameterException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 컨트롤러 이후에서 난 예외를 api-spec.md 1.4 모양으로 바꾼다.
 * Security 단계의 401·403은 여기 닿지 않으므로 common.security의 처리기가 맡는다(개발_적용_가이드.md 5장).
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusiness(BusinessException e) {
        ErrorCode code = e.getErrorCode();
        if (code.getStatus().is5xxServerError()) {
            log.error("비즈니스 오류 code={} message={}", code.name(), e.getMessage(), e);
        }
        return toResponse(ErrorResponse.of(code, e.getMessage()));
    }

    /** @RequestBody @Valid 실패: 어느 칸이 틀렸는지 errors에 담는다. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleNotValid(MethodArgumentNotValidException e) {
        List<ErrorResponse.FieldError> errors = e.getBindingResult().getFieldErrors().stream()
                .map(fe -> new ErrorResponse.FieldError(fe.getField(), fe.getDefaultMessage()))
                .toList();
        return toResponse(ErrorResponse.invalidInput(errors));
    }

    /** @RequestParam·@PathVariable 검증 실패 (예: 닉네임 중복 확인의 nickname 쿼리). */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ErrorResponse> handleMethodValidation(HandlerMethodValidationException e) {
        List<ErrorResponse.FieldError> errors = e.getParameterValidationResults().stream()
                .flatMap(r -> r.getResolvableErrors().stream()
                        .map(err -> new ErrorResponse.FieldError(
                                r.getMethodParameter().getParameterName(), err.getDefaultMessage())))
                .toList();
        return toResponse(ErrorResponse.invalidInput(errors));
    }

    /**
     * 본문이 JSON이 아니거나 타입이 틀림, 필수 쿼리 누락, 경로·쿼리 타입 불일치,
     * 쿼리 값이 UTF-8로 풀리지 않음(예: 한글 닉네임을 다른 인코딩으로 보낸 중복 확인 요청).
     */
    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class,
            InvalidParameterException.class
    })
    public ResponseEntity<ErrorResponse> handleBadRequest(Exception e) {
        return toResponse(ErrorResponse.invalidInput(List.of()));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResource(NoResourceFoundException e) {
        return toResponse(ErrorResponse.of(ErrorCode.NOT_FOUND));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        return toResponse(ErrorResponse.of(ErrorCode.METHOD_NOT_ALLOWED));
    }

    /** 예상하지 못한 오류. 원인은 로그에만 남기고 응답에는 스택·DB 메시지를 넣지 않는다. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception e) {
        log.error("처리하지 못한 예외", e);
        return toResponse(ErrorResponse.of(ErrorCode.INTERNAL_ERROR));
    }

    /** 서버 multipart 한도(spring.servlet.multipart.max-file-size)를 넘은 업로드. 2MB 판정은 서비스가 먼저 한다. */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> handleMaxUploadSize(MaxUploadSizeExceededException e) {
        return toResponse(ErrorResponse.of(ErrorCode.FILE_TOO_LARGE));
    }

    /** multipart가 아닌 요청을 업로드 API로 보냈거나 본문이 깨진 경우 */
    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<ErrorResponse> handleMultipart(MultipartException e) {
        return toResponse(ErrorResponse.invalidInput(List.of()));
    }

    private ResponseEntity<ErrorResponse> toResponse(ErrorResponse body) {
        return ResponseEntity.status(body.status()).body(body);
    }
}
