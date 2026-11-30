package com.booktalk.post.dto;

import com.booktalk.member.entity.Member;

/** 글·댓글 작성자 (api-spec.md 7장). 이메일 등 다른 회원 정보는 넣지 않는다. */
public record WriterResponse(Long memberId, String nickname) {

    public static WriterResponse from(Member member) {
        return new WriterResponse(member.getId(), member.getNickname());
    }
}
