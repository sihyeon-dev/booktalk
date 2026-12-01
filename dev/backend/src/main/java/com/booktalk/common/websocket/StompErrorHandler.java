package com.booktalk.common.websocket;

import com.booktalk.common.exception.ErrorCode;
import com.booktalk.common.exception.ErrorResponse;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.util.MimeTypeUtils;
import org.springframework.web.socket.messaging.StompSubProtocolErrorHandler;
import tools.jackson.databind.ObjectMapper;

/**
 * 클라이언트 프레임 처리 실패를 ERROR 프레임으로 알린다 (api-spec.md 4.2).
 * 이 처리기를 등록하지 않으면 인터셉터가 SUBSCRIBE를 거부해도 서버 로그만 남고 클라이언트에는 아무것도 가지 않아,
 * 프론트가 구독 실패를 알 수 없었다(2026-12-01 확인). ERROR 프레임의 message 헤더는 오류 코드,
 * 본문은 REST와 같은 오류 JSON이다. STOMP 규칙대로 ERROR 뒤에는 연결이 닫히므로 프론트는 다시 연결한다.
 */
@Slf4j
@RequiredArgsConstructor
public class StompErrorHandler extends StompSubProtocolErrorHandler {

    private final ObjectMapper objectMapper;

    @Override
    public Message<byte[]> handleClientMessageProcessingError(Message<byte[]> clientMessage, Throwable ex) {
        ErrorCode code = findCode(ex);
        if (code == ErrorCode.INTERNAL_ERROR) {
            log.error("STOMP 프레임 처리 실패", ex);
        }
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.ERROR);
        accessor.setMessage(code.name());
        accessor.setContentType(MimeTypeUtils.APPLICATION_JSON);
        accessor.setLeaveMutable(true);
        byte[] body = objectMapper.writeValueAsString(ErrorResponse.of(code)).getBytes(StandardCharsets.UTF_8);
        return MessageBuilder.createMessage(body, accessor.getMessageHeaders());
    }

    /** 채널이 예외를 감싸 보낼 수 있으므로 원인을 따라가며 거부 코드를 찾는다. 없으면 예상하지 못한 오류. */
    private static ErrorCode findCode(Throwable ex) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t instanceof StompRejectedException rejected) {
                return rejected.getErrorCode();
            }
        }
        return ErrorCode.INTERNAL_ERROR;
    }
}
