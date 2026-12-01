package com.booktalk.chat.dto;

import com.booktalk.chat.entity.ChatParticipant;
import java.time.LocalDateTime;

/** 참여자 목록의 한 사람 (api-spec.md 4.1, 채팅 화면 오른쪽 영역). joinedAt은 마지막 입장 시각. */
public record ParticipantResponse(Long memberId, String nickname, boolean owner, LocalDateTime joinedAt) {

    public static ParticipantResponse from(ChatParticipant participant, boolean owner) {
        return new ParticipantResponse(participant.getMember().getId(), participant.getMember().getNickname(),
                owner, participant.getJoinedAt());
    }
}
