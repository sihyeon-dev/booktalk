package com.booktalk.chat.dto;

import com.booktalk.book.entity.Edition;
import com.booktalk.chat.entity.ChatMessage;
import com.booktalk.chat.entity.ChatRoom;
import com.booktalk.chat.entity.RoomStatus;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 대화방 카드 (api-spec.md 4.1). 목록의 한 항목이자 GET /api/rooms/{roomId}, 개설·입장 응답.
 * 비회원에게도 보이는 "겉" 정보이고, joined·owner만 토큰이 있을 때 계산한다.
 */
public record RoomCardResponse(
        Long roomId,
        String title,
        List<String> tags,
        RoomStatus status,
        Book book,
        long participantCount,
        int maxMembers,
        long messageCount,
        LastMessage lastMessage,
        LocalDateTime createdAt,
        boolean joined,
        boolean owner
) {

    /** 카드 표지는 개설 때 고른 판본, workId는 방이 속한 작품. */
    public record Book(Long workId, String isbn13, String title, String author, String thumbnailUrl) {

        static Book from(ChatRoom room) {
            Edition edition = room.getEdition();
            return new Book(room.getWork().getId(), edition.getIsbn13(), edition.getTitle(),
                    edition.getAuthors(), edition.getThumbnailUrl());
        }
    }

    /** 최근 일반 메시지 1건. 시스템 메시지는 넣지 않는다. 없으면 lastMessage 자체가 null. */
    public record LastMessage(String nickname, String content, LocalDateTime createdAt) {

        static LastMessage from(ChatMessage message) {
            String nickname = message.getSender() == null ? null : message.getSender().getNickname();
            return new LastMessage(nickname, message.getContent(), message.getCreatedAt());
        }
    }

    public static RoomCardResponse of(ChatRoom room, List<String> tags, long participantCount, long messageCount,
                                      ChatMessage lastMessage, boolean joined, boolean owner) {
        return new RoomCardResponse(room.getId(), room.getTitle(), tags, room.getStatus(), Book.from(room),
                participantCount, room.getMaxMembers(), messageCount,
                lastMessage == null ? null : LastMessage.from(lastMessage),
                room.getCreatedAt(), joined, owner);
    }
}
