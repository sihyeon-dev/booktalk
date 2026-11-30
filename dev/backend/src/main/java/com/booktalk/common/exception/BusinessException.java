package com.booktalk.common.exception;

import lombok.Getter;

/**
 * 서비스가 규칙 위반을 알리는 유일한 예외. 상황별 예외 클래스를 만들지 않고 ErrorCode로 구분한다
 * (개발_적용_가이드.md 2장 ⑦). 예: throw new BusinessException(ErrorCode.ROOM_FULL)
 */
@Getter
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    /** 기본 문구 대신 상황에 맞는 문구를 줄 때 (code는 그대로). */
    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }
}
