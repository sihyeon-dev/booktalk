package com.booktalk.chat.controller;

import com.booktalk.chat.dto.ChatSendRequest;
import com.booktalk.chat.service.ChatRoomService;
import com.booktalk.chat.websocket.StompPrincipal;
import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;
import com.booktalk.common.exception.ErrorResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.converter.MessageConversionException;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.support.MethodArgumentTypeMismatchException;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.stereotype.Controller;

/**
 * STOMP 메시지 보내기 (api-spec.md 4.2). SEND /app/rooms/{roomId}/messages.
 * 저장된 메시지는 서비스가 발행한 이벤트를 받아 커밋 뒤 /topic/rooms/{roomId}로 나간다(ChatMessageBroadcaster).
 * STOMP 오류는 @RestControllerAdvice에 닿지 않으므로 여기서 같은 오류 모양으로 보낸 사람에게만 돌려준다.
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class ChatMessageController {

    private final ChatRoomService chatRoomService;

    /** 연결 사용자는 인터셉터가 CONNECT 때 StompPrincipal로 붙여 두었다(없으면 SEND 단계에서 이미 거부). */
    @MessageMapping("/rooms/{roomId}/messages")
    public void send(@DestinationVariable Long roomId, @Payload ChatSendRequest request, StompPrincipal principal) {
        chatRoomService.sendMessage(roomId, principal.memberId(), request.content());
    }

    @MessageExceptionHandler(BusinessException.class)
    @SendToUser(destinations = "/queue/errors", broadcast = false)
    public ErrorResponse handleBusiness(BusinessException e) {
        return ErrorResponse.of(e.getErrorCode(), e.getMessage());
    }

    /** 본문이 JSON이 아니거나 모양이 틀림, 방 번호가 숫자가 아님. */
    @MessageExceptionHandler({MessageConversionException.class, MethodArgumentTypeMismatchException.class})
    @SendToUser(destinations = "/queue/errors", broadcast = false)
    public ErrorResponse handleBadMessage(Exception e) {
        return ErrorResponse.invalidInput(List.of());
    }

    @MessageExceptionHandler(Exception.class)
    @SendToUser(destinations = "/queue/errors", broadcast = false)
    public ErrorResponse handleUnexpected(Exception e) {
        log.error("STOMP 메시지 처리 중 예상하지 못한 오류", e);
        return ErrorResponse.of(ErrorCode.INTERNAL_ERROR);
    }
}
