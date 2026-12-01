package com.booktalk.chat.repository;

/** 방 id별 개수 (참여자 수, 일반 메시지 수). */
public record RoomCount(Long roomId, long count) {
}
