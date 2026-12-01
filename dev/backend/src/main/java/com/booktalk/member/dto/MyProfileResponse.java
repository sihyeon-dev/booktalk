package com.booktalk.member.dto;

import com.booktalk.member.entity.Member;
import com.booktalk.member.entity.Role;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * 마이페이지 내 정보 GET /api/members/me/profile (api-spec.md 2장, W-17). 이메일·가입일은 마이페이지에서만 쓰므로
 * 로그인 응답과 같은 DTO인 MemberResponse에 넣지 않고 따로 둔다(로그인 응답·브라우저 저장소에 이메일을 싣지 않게).
 */
public record MyProfileResponse(Long memberId, String email, String nickname, Role role, LocalDateTime createdAt) {

    public static MyProfileResponse from(Member member) {
        return new MyProfileResponse(member.getId(), member.getEmail(), member.getNickname(), member.getRole(),
                member.getCreatedAt().truncatedTo(ChronoUnit.SECONDS));
    }
}
