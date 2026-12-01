package com.booktalk.chat.service;

import com.booktalk.chat.dto.ChatMessageResponse;

/**
 * 메시지가 저장됐다는 스프링 이벤트. 서비스가 트랜잭션 안에서 발행하고, STOMP 발행기가 커밋이 끝난 뒤
 * (@TransactionalEventListener AFTER_COMMIT) /topic/rooms/{roomId}로 보낸다(architecture.md 3.2).
 * 롤백되면 듣는 쪽이 불리지 않아, 저장되지 않은 메시지가 퍼지지 않는다.
 *
 * @param event 시스템 메시지의 사건 종류. 일반 메시지와 개설 메시지는 null
 */
public record ChatMessageCreatedEvent(Long roomId, ChatMessageResponse message, RoomEvent event) {
}
