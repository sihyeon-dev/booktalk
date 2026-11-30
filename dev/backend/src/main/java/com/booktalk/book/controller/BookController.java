package com.booktalk.book.controller;

import com.booktalk.auth.jwt.LoginMember;
import com.booktalk.book.dto.BookDetailResponse;
import com.booktalk.book.dto.BookSearchItem;
import com.booktalk.book.service.BookDetailService;
import com.booktalk.book.support.ValidIsbn13;
import com.booktalk.common.response.SliceResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 책 API (api-spec.md 3장). GET /api/books/** 는 누구나 호출할 수 있다(api-spec.md 10장).
 * 검색은 호출 제한 인터셉터를 지난다(개발_적용_가이드.md 4장).
 */
@RestController
@RequestMapping("/api/books")
@RequiredArgsConstructor
public class BookController {

    private final BookDetailService bookDetailService;

    @GetMapping("/search")
    public ResponseEntity<SliceResponse<BookSearchItem>> search(
            @RequestParam(defaultValue = "")
            @NotBlank(message = "검색어를 입력해 주세요.")
            @Size(max = 100, message = "검색어는 100자 이하입니다.")
            String query,
            @RequestParam(required = false)
            @Pattern(regexp = "title|isbn|publisher|person", message = "검색 대상은 title·isbn·publisher·person 중 하나입니다.")
            String target,
            @RequestParam(defaultValue = "accuracy")
            @Pattern(regexp = "accuracy|latest", message = "정렬은 accuracy·latest 중 하나입니다.")
            String sort,
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "page는 0~49입니다.") @Max(value = 49, message = "page는 0~49입니다.")
            int page,
            @RequestParam(defaultValue = "20")
            @Min(value = 1, message = "size는 1~50입니다.") @Max(value = 50, message = "size는 1~50입니다.")
            int size,
            @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(bookDetailService.search(query, target, sort, page, size, memberId(loginMember)));
    }

    @GetMapping("/{isbn13}")
    public ResponseEntity<BookDetailResponse> detail(
            @PathVariable @ValidIsbn13 String isbn13,
            @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(bookDetailService.getDetail(isbn13, memberId(loginMember)));
    }

    private static Long memberId(LoginMember loginMember) {
        return loginMember == null ? null : loginMember.memberId();
    }
}
