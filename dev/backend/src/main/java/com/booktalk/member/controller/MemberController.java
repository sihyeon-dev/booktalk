package com.booktalk.member.controller;

import com.booktalk.auth.jwt.LoginMember;
import com.booktalk.common.response.PageResponse;
import com.booktalk.member.dto.MemberResponse;
import com.booktalk.member.dto.MyCommentItem;
import com.booktalk.member.dto.MyPostItem;
import com.booktalk.member.dto.MyProfileResponse;
import com.booktalk.member.dto.NicknameUpdateRequest;
import com.booktalk.member.dto.PasswordChangeRequest;
import com.booktalk.member.service.MemberService;
import com.booktalk.member.service.MyActivityService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 회원 API (api-spec.md 2장). /api/members/** 는 Security에서 회원만 통과한다.
 * 마이페이지(W-17): 내 정보, 닉네임·비밀번호 변경, 활동 내역(페이지 번호, size 15·30·50, 기본 15).
 */
@RestController
@RequestMapping("/api/members")
@RequiredArgsConstructor
public class MemberController {

    private static final String PAGE_MESSAGE = "page는 0~100000입니다.";
    private static final String SIZE_PATTERN = "15|30|50";
    private static final String SIZE_MESSAGE = "보기 개수는 15·30·50 중 하나입니다.";

    private final MemberService memberService;
    private final MyActivityService activityService;

    @GetMapping("/me")
    public ResponseEntity<MemberResponse> me(@AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(memberService.getMe(loginMember.memberId()));
    }

    @GetMapping("/me/profile")
    public ResponseEntity<MyProfileResponse> profile(@AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(memberService.getProfile(loginMember.memberId()));
    }

    /** 닉네임 변경. 바뀐 내 정보(로그인 응답의 member와 같은 모양)를 돌려줘 프론트가 저장된 닉네임을 바로 맞춘다. */
    @PatchMapping("/me")
    public ResponseEntity<MemberResponse> changeNickname(@AuthenticationPrincipal LoginMember loginMember,
                                                         @Valid @RequestBody NicknameUpdateRequest request) {
        return ResponseEntity.ok(memberService.changeNickname(loginMember.memberId(), request));
    }

    @PatchMapping("/me/password")
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal LoginMember loginMember,
                                               @Valid @RequestBody PasswordChangeRequest request) {
        memberService.changePassword(loginMember.memberId(), request);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me/posts")
    public ResponseEntity<PageResponse<MyPostItem>> myPosts(
            @AuthenticationPrincipal LoginMember loginMember,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = PAGE_MESSAGE)
            @Max(value = 100000, message = PAGE_MESSAGE) int page,
            @RequestParam(defaultValue = "15") @Pattern(regexp = SIZE_PATTERN, message = SIZE_MESSAGE) String size) {
        return ResponseEntity.ok(activityService.getMyPosts(loginMember.memberId(), page, Integer.parseInt(size)));
    }

    @GetMapping("/me/comments")
    public ResponseEntity<PageResponse<MyCommentItem>> myComments(
            @AuthenticationPrincipal LoginMember loginMember,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = PAGE_MESSAGE)
            @Max(value = 100000, message = PAGE_MESSAGE) int page,
            @RequestParam(defaultValue = "15") @Pattern(regexp = SIZE_PATTERN, message = SIZE_MESSAGE) String size) {
        return ResponseEntity.ok(activityService.getMyComments(loginMember.memberId(), page, Integer.parseInt(size)));
    }
}
