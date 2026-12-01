package com.booktalk.common.websocket;

import com.booktalk.common.exception.ErrorCode;
import lombok.Getter;
import org.springframework.messaging.MessageDeliveryException;

/**
 * STOMP 인터셉터가 CONNECT·SUBSCRIBE·SEND를 거부할 때 던진다. StompErrorHandler가 이 코드로 ERROR 프레임을 만든다.
 * (메시지 처리 중 오류는 BusinessException → @MessageExceptionHandler → /user/queue/errors로 따로 간다.)
 */
@Getter
public class StompRejectedException extends MessageDeliveryException {

    private final ErrorCode errorCode;

    public StompRejectedException(ErrorCode errorCode) {
        super(errorCode.name());
        this.errorCode = errorCode;
    }
}
