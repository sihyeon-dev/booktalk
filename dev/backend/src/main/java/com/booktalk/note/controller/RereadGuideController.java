package com.booktalk.note.controller;

import com.booktalk.auth.jwt.LoginMember;
import com.booktalk.note.dto.RereadGuideResponse;
import com.booktalk.note.service.RereadGuideService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 재독 가이드 API (api-spec.md 6장). 회원 전용(SecurityConfig의 /api/** 기본값).
 * 만들기·다시 만들기는 같은 줄을 덮어쓰므로 201이 아니라 200으로 돌려준다.
 */
@RestController
@RequestMapping("/api/works/{workId}/reread-guide")
@RequiredArgsConstructor
public class RereadGuideController {

    private final RereadGuideService guideService;

    @GetMapping
    public ResponseEntity<RereadGuideResponse> get(
            @PathVariable Long workId,
            @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(guideService.get(loginMember.memberId(), workId));
    }

    @PostMapping
    public ResponseEntity<RereadGuideResponse> generate(
            @PathVariable Long workId,
            @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(guideService.generate(loginMember.memberId(), workId));
    }
}
