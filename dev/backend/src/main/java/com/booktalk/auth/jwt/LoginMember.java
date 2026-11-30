package com.booktalk.auth.jwt;

import com.booktalk.member.entity.Role;

/**
 * 토큰에서 꺼낸 로그인 사용자. 컨트롤러에서 @AuthenticationPrincipal LoginMember로 받는다.
 * 토큰에는 memberId와 role만 있다(api-spec.md 1.2). 닉네임 등은 필요할 때 서비스가 조회한다.
 */
public record LoginMember(Long memberId, Role role) {
}
