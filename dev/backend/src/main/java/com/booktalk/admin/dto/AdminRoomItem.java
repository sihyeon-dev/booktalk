package com.booktalk.admin.dto;

import com.booktalk.chat.entity.ChatRoom;
import com.booktalk.chat.entity.RoomStatus;
import java.time.LocalDateTime;

/** 관리자 대화방 표의 한 줄 (api-spec.md 9장). 전원 퇴장으로 끝난 방은 방장이 null이다. */
public record AdminRoomItem(Long roomId, String title, String bookTitle, String ownerNickname,
                            long participantCount, int maxMembers, RoomStatus status,
                            LocalDateTime createdAt, LocalDateTime lastMessageAt) {

    public static AdminRoomItem of(ChatRoom room, long participantCount) {
        return new AdminRoomItem(room.getId(), room.getTitle(), room.getWork().getTitle(),
                room.getOwner() == null ? null : room.getOwner().getNickname(), participantCount,
                room.getMaxMembers(), room.getStatus(), room.getCreatedAt(), room.getLastMessageAt());
    }
}
