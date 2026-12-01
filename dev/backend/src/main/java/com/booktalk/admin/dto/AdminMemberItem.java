package com.booktalk.admin.dto;

import com.booktalk.member.entity.Member;
import com.booktalk.member.entity.Role;
import java.time.LocalDateTime;

/** 관리자 회원 표의 한 줄 (api-spec.md 9장). */
public record AdminMemberItem(Long memberId, String email, String nickname, Role role, LocalDateTime createdAt) {

    public static AdminMemberItem from(Member member) {
        return new AdminMemberItem(member.getId(), member.getEmail(), member.getNickname(), member.getRole(),
                member.getCreatedAt());
    }
}
