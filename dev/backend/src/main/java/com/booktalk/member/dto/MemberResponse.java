package com.booktalk.member.dto;

import com.booktalk.member.entity.Member;
import com.booktalk.member.entity.Role;

/**
 * 내 정보 응답이자 로그인 응답의 member (api-spec.md 2장). 같은 DTO를 써서 이름이 어긋나지 않게 한다.
 * 프론트가 새로고침 후 이 이름으로 닉네임·권한을 맞추므로 필드 이름을 바꾸지 않는다.
 */
public record MemberResponse(Long memberId, String nickname, Role role) {

    public static MemberResponse from(Member member) {
        return new MemberResponse(member.getId(), member.getNickname(), member.getRole());
    }
}
