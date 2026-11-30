package com.booktalk.member.controller;

import com.booktalk.auth.jwt.LoginMember;
import com.booktalk.member.dto.MemberResponse;
import com.booktalk.member.service.MemberService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 회원 API (api-spec.md 2장). /api/members/** 는 Security에서 회원만 통과한다. */
@RestController
@RequestMapping("/api/members")
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;

    @GetMapping("/me")
    public ResponseEntity<MemberResponse> me(@AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(memberService.getMe(loginMember.memberId()));
    }
}
