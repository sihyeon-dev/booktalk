package com.booktalk.chat.service;

/**
 * 방 상태가 바뀐 사건 (api-spec.md 4.2 `event`, 제안). 프론트가 참여자 목록·방 정보를 다시 불러올지 판단한다.
 * 개설 메시지처럼 화면을 바꿀 필요가 없는 시스템 메시지는 사건 없이(null) 보낸다.
 */
public enum RoomEvent {
    JOIN,
    LEAVE,
    OWNER_CHANGED,
    ROOM_UPDATED,
    ROOM_ENDED,
    ROOM_CLOSED
}
