package com.booktalk.library.controller;

import com.booktalk.auth.jwt.LoginMember;
import com.booktalk.common.response.PageResponse;
import com.booktalk.library.dto.GuestbookRequest;
import com.booktalk.library.dto.GuestbookResponse;
import com.booktalk.library.dto.ShelfLikeResponse;
import com.booktalk.library.service.ShelfSocialService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 서재 좋아요·방명록 (api-spec.md 5.2). 방명록 조회만 누구나이고(GET 공개 경로) 나머지는 회원이다(api-spec.md 10장).
 * 비공개 서재, 방명록 삭제 권한(작성자·서재 주인·관리자) 확인은 서비스가 한다.
 */
@RestController
@RequiredArgsConstructor
public class ShelfSocialController {

    private final ShelfSocialService shelfSocialService;

    @PostMapping("/api/shelves/{shelfId}/like")
    public ResponseEntity<ShelfLikeResponse> like(@PathVariable Long shelfId,
                                                  @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(shelfSocialService.like(shelfId, loginMember.memberId()));
    }

    @DeleteMapping("/api/shelves/{shelfId}/like")
    public ResponseEntity<Void> unlike(@PathVariable Long shelfId,
                                       @AuthenticationPrincipal LoginMember loginMember) {
        shelfSocialService.unlike(shelfId, loginMember.memberId());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/shelves/{shelfId}/guestbook")
    public ResponseEntity<PageResponse<GuestbookResponse>> guestbook(
            @PathVariable Long shelfId,
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "page는 0~100000입니다.") @Max(value = 100000, message = "page는 0~100000입니다.")
            int page,
            @RequestParam(defaultValue = "10")
            @Min(value = 1, message = "size는 1~50입니다.") @Max(value = 50, message = "size는 1~50입니다.")
            int size,
            @AuthenticationPrincipal LoginMember loginMember) {
        Long viewerId = loginMember == null ? null : loginMember.memberId();
        return ResponseEntity.ok(shelfSocialService.getGuestbook(shelfId, viewerId, page, size));
    }

    @PostMapping("/api/shelves/{shelfId}/guestbook")
    public ResponseEntity<GuestbookResponse> write(@PathVariable Long shelfId,
                                                   @RequestBody @Valid GuestbookRequest request,
                                                   @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(shelfSocialService.write(shelfId, loginMember.memberId(), request.content()));
    }

    @DeleteMapping("/api/guestbook/{guestbookId}")
    public ResponseEntity<Void> delete(@PathVariable Long guestbookId,
                                       @AuthenticationPrincipal LoginMember loginMember) {
        shelfSocialService.delete(guestbookId, loginMember.memberId());
        return ResponseEntity.noContent().build();
    }
}
