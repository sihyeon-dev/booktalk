package com.booktalk.chat.entity;

/** chat_room.status (db-design.md 4장). */
public enum RoomStatus {
    /** 진행 중. 대화방 탐색에 보이고 새로 들어올 수 있다. */
    OPEN,
    /** 방장 종료 또는 전원 퇴장. 참여 중이던 사람만 지난 메시지를 읽는다. */
    ENDED,
    /** 관리자 폐쇄. */
    CLOSED
}
