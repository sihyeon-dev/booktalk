package com.booktalk.chat.dto;

/** STOMP 보내기 본문 (api-spec.md 4.2): { "content": "..." }. 길이 확인(1~1000자)은 서비스가 한다. */
public record ChatSendRequest(String content) {

    public static final int MAX_CONTENT_LENGTH = 1000;
}
