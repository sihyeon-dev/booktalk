package com.booktalk.library.controller;

import com.booktalk.auth.jwt.LoginMember;
import com.booktalk.common.response.SliceResponse;
import com.booktalk.library.dto.ShelfBookResponse;
import com.booktalk.library.dto.ShelfCardResponse;
import com.booktalk.library.dto.ShelfViewResponse;
import com.booktalk.library.service.LibraryService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 서재 탐색과 다른 사람의 서재 (api-spec.md 5.2). 모두 누구나 볼 수 있고(GET 공개 경로, api-spec.md 10장),
 * 비공개 서재를 주인·관리자만 보게 하는 확인은 서비스가 한다. 내 서재(/api/shelves/me)는 MyShelfController.
 */
@RestController
@RequestMapping("/api/shelves")
@RequiredArgsConstructor
public class ShelfController {

    private final LibraryService libraryService;

    @GetMapping
    public ResponseEntity<SliceResponse<ShelfCardResponse>> list(
            @RequestParam(defaultValue = "RECENT")
            @Pattern(regexp = "RECENT|LIKES", message = "sort는 RECENT·LIKES 중 하나입니다.")
            String sort,
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "page는 0 이상입니다.")
            int page,
            @RequestParam(defaultValue = "20")
            @Min(value = 1, message = "size는 1~50입니다.") @Max(value = 50, message = "size는 1~50입니다.")
            int size) {
        return ResponseEntity.ok(libraryService.getShelves(sort, page, size));
    }

    @GetMapping("/{shelfId}")
    public ResponseEntity<ShelfViewResponse> shelf(@PathVariable Long shelfId,
                                                   @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(libraryService.getShelf(shelfId, memberId(loginMember)));
    }

    @GetMapping("/{shelfId}/books")
    public ResponseEntity<List<ShelfBookResponse>> books(@PathVariable Long shelfId,
                                                         @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(libraryService.getShelfBooks(shelfId, memberId(loginMember)));
    }

    /** 비회원(토큰 없음·틀림)이면 null */
    private static Long memberId(LoginMember loginMember) {
        return loginMember == null ? null : loginMember.memberId();
    }
}
