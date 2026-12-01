package com.booktalk.chat.entity;

/** chat_message.type (db-design.md 4장). 카드의 메시지 수·최근 메시지·인기 정렬은 TALK만 센다. */
public enum MessageType {
    TALK,
    SYSTEM
}
